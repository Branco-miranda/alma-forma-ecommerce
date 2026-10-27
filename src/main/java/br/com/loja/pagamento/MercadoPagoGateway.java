package br.com.loja.pagamento;

import br.com.loja.config.PagamentosProperties;
import br.com.loja.model.MetodoPagamento;
import br.com.loja.model.StatusCobranca;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Mercado Pago com Checkout Pro (página de pagamento hospedada), conforme
 * mercadopago.com.br/developers:
 * <ul>
 *   <li>POST /checkout/preferences cria a página; boleto e o método não escolhido ficam de fora
 *       ({@code payment_methods.excluded_payment_types});</li>
 *   <li>PUT /checkout/preferences/{id} encerra a página (vigência termina agora);</li>
 *   <li>GET /v1/payments/{id} é a consulta em que a loja confia antes de liberar qualquer coisa;</li>
 *   <li>o webhook é validado pelo cabeçalho x-signature ({@link AssinaturaMercadoPago}).</li>
 * </ul>
 * Nenhum corpo de resposta vai para o log: o pagamento traz dados do pagador.
 */
@Component
public class MercadoPagoGateway implements GatewayPagamento {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoGateway.class);

    /** Formato de data aceito pelo Mercado Pago (ISO 8601 com milissegundos e fuso). */
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
            .withZone(ZoneId.of("America/Sao_Paulo"));
    /** A documentação do Pix pede pelo menos 30 minutos de validade para o código. */
    private static final Duration VALIDADE_MINIMA_PIX = Duration.ofMinutes(31);
    private static final Pattern ID_PAGAMENTO = Pattern.compile("^[0-9]{1,20}$");

    // payment_type_id do Mercado Pago no Brasil. Pix é "bank_transfer"; boleto e lotérica são "ticket" e "atm".
    private static final List<Tipo> SO_PIX = List.of(new Tipo("ticket"), new Tipo("atm"), new Tipo("credit_card"),
            new Tipo("debit_card"), new Tipo("prepaid_card"));
    private static final List<Tipo> SO_CARTAO = List.of(new Tipo("ticket"), new Tipo("atm"), new Tipo("bank_transfer"));

    private final PagamentosProperties.MercadoPago config;
    private final RestClient cliente;
    private final ObjectMapper json;

    public MercadoPagoGateway(PagamentosProperties propriedades, ObjectMapper json) {
        this.config = propriedades.mercadoPago();
        this.json = json;
        HttpClient http = HttpClient.newBuilder().connectTimeout(config.tempoConexao()).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(config.tempoResposta());
        this.cliente = RestClient.builder()
                .requestFactory(fabrica)
                .baseUrl(config.urlApi())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
        if (!config.configurado()) {
            log.warn("Pagamento: Mercado Pago sem MERCADO_PAGO_ACCESS_TOKEN; os pedidos ficam aguardando pagamento combinado à mão.");
        } else {
            log.info("Pagamento: Mercado Pago em modo {}.", config.teste() ? "TESTE" : "PRODUÇÃO");
        }
        if (config.configurado() && !config.webhookConfigurado()) {
            log.warn("Pagamento: sem MERCADO_PAGO_WEBHOOK_SECRET; todas as notificações serão recusadas "
                    + "(o pagamento ainda é conferido quando o cliente volta à loja).");
        }
    }

    @Override
    public boolean configurado() {
        return config.configurado();
    }

    @Override
    public Checkout criarCheckout(NovaCobranca c) {
        if (!configurado()) {
            throw new PagamentoIndisponivelException("Mercado Pago não configurado.", null);
        }
        boolean pix = c.metodo() == MetodoPagamento.PIX;
        Instant validadePix = pix ? maisTarde(c.expiraEm(), Instant.now().plus(VALIDADE_MINIMA_PIX)) : null;
        Preferencia corpo = new Preferencia(
                List.of(new Item(c.referencia(), c.descricao(), 1, c.valor(), "BRL")),
                c.emailPagador() == null ? null : new Pagador(c.emailPagador()),
                c.referencia(),
                c.urlNotificacao(),
                new UrlsDeVolta(c.urlRetorno(), c.urlRetorno(), c.urlRetorno()),
                // A volta automática só é aceita com URL HTTPS (mesma regra da notificação).
                c.urlRetorno().startsWith("https://") ? "approved" : null,
                new MeiosDePagamento(pix ? SO_PIX : SO_CARTAO, pix ? 1 : c.parcelasMaximas()),
                true,
                FORMATO_DATA.format(c.expiraEm()),
                validadePix == null ? null : FORMATO_DATA.format(validadePix));
        JsonNode resposta;
        try {
            resposta = cliente.post().uri("/checkout/preferences")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.accessToken())
                    // Repetir a mesma cobrança (ex.: tempo limite) não cria uma segunda página.
                    .header("X-Idempotency-Key", c.referencia())
                    .body(corpo)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            log.warn("Mercado Pago não criou a página de pagamento: {}", motivo(e));
            throw new PagamentoIndisponivelException("Mercado Pago indisponível.", e);
        }
        String id = resposta == null ? "" : resposta.path("id").asString("");
        String url = resposta == null ? "" : resposta.path(config.teste() ? "sandbox_init_point" : "init_point").asString("");
        if (url.isBlank() && resposta != null) {
            url = resposta.path("init_point").asString("");
        }
        if (id.isBlank() || !url.startsWith("https://")) {
            log.warn("Mercado Pago respondeu sem ID ou endereço da página de pagamento.");
            throw new PagamentoIndisponivelException("Resposta inesperada do Mercado Pago.", null);
        }
        return new Checkout(id, url);
    }

    @Override
    public void encerrarCheckout(String checkoutId) {
        if (!configurado() || checkoutId == null || checkoutId.isBlank()) {
            return;
        }
        try {
            cliente.put().uri("/checkout/preferences/{id}", checkoutId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.accessToken())
                    .body(new Encerramento(true, FORMATO_DATA.format(Instant.now())))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Não foi possível encerrar a página de pagamento {}: {}", checkoutId, motivo(e));
        }
    }

    @Override
    public Optional<PagamentoConsultado> consultar(String pagamentoId) {
        if (!configurado()) {
            throw new PagamentoIndisponivelException("Mercado Pago não configurado.", null);
        }
        if (pagamentoId == null || !ID_PAGAMENTO.matcher(pagamentoId).matches()) {
            return Optional.empty();
        }
        JsonNode p;
        try {
            p = cliente.get().uri("/v1/payments/{id}", pagamentoId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.accessToken())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            log.warn("Consulta do pagamento {} no Mercado Pago falhou: {}", pagamentoId, motivo(e));
            throw new PagamentoIndisponivelException("Mercado Pago indisponível.", e);
        }
        if (p == null || p.path("id").isMissingNode()) {
            return Optional.empty();
        }
        BigDecimal valor;
        try {
            valor = new BigDecimal(p.path("transaction_amount").asString("").trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            log.warn("Pagamento {} sem valor legível no Mercado Pago.", pagamentoId);
            return Optional.empty();
        }
        String detalhe = p.path("status_detail").asString("");
        return Optional.of(new PagamentoConsultado(p.path("id").asString(), p.path("external_reference").asString(""),
                status(p.path("status").asString(""), detalhe), detalhe.isBlank() ? null : detalhe, valor,
                p.path("currency_id").asString("")));
    }

    /**
     * O Mercado Pago manda {@code ?data.id=123&type=payment} na URL e um JSON com type, action e data.id.
     * A assinatura cobre o data.id da URL, então é ele que vale.
     */
    @Override
    public Optional<String> lerNotificacao(NotificacaoRecebida n) {
        if (!config.webhookConfigurado()) {
            log.error("Notificação do Mercado Pago recusada: MERCADO_PAGO_WEBHOOK_SECRET não configurado.");
            throw new NotificacaoInvalidaException("Assinatura secreta não configurada.");
        }
        String idRecurso = n.parametros().get("data.id");
        if (!AssinaturaMercadoPago.valida(n.cabecalhos().get("x-signature"), n.cabecalhos().get("x-request-id"),
                idRecurso, config.webhookSecret())) {
            throw new NotificacaoInvalidaException("Assinatura do Mercado Pago inválida.");
        }
        String tipo = n.parametros().get("type");
        if (tipo == null) {
            tipo = tipoDoCorpo(n.corpo());
        }
        if (!"payment".equals(tipo) || idRecurso == null || !ID_PAGAMENTO.matcher(idRecurso).matches()) {
            return Optional.empty();
        }
        return Optional.of(idRecurso);
    }

    private String tipoDoCorpo(String corpo) {
        if (corpo == null || corpo.isBlank()) {
            return null;
        }
        try {
            return json.readTree(corpo).path("type").asString(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Status do Mercado Pago → status da cobrança. */
    static StatusCobranca status(String status, String detalhe) {
        return switch (status) {
            case "approved" -> StatusCobranca.APROVADA;
            case "in_process" -> StatusCobranca.EM_ANALISE;
            case "rejected" -> StatusCobranca.RECUSADA;
            case "cancelled" -> "expired".equals(detalhe) ? StatusCobranca.EXPIRADA : StatusCobranca.CANCELADA;
            case "refunded" -> StatusCobranca.REEMBOLSADA;
            case "charged_back", "in_mediation" -> StatusCobranca.CONTESTADA;
            // pending, authorized e qualquer status novo: ainda não é dinheiro confirmado.
            default -> StatusCobranca.PENDENTE;
        };
    }

    /** Só o status HTTP: mensagens de erro do RestClient podem trazer o corpo da resposta. */
    private static String motivo(RestClientException e) {
        return e instanceof RestClientResponseException r ? "HTTP " + r.getStatusCode().value() : e.getClass().getSimpleName();
    }

    private static Instant maisTarde(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    // Corpo da preferência, com os nomes de campo do Mercado Pago.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Preferencia(List<Item> items, Pagador payer,
                       @JsonProperty("external_reference") String externalReference,
                       @JsonProperty("notification_url") String notificationUrl,
                       @JsonProperty("back_urls") UrlsDeVolta backUrls,
                       @JsonProperty("auto_return") String autoReturn,
                       @JsonProperty("payment_methods") MeiosDePagamento paymentMethods,
                       boolean expires,
                       @JsonProperty("expiration_date_to") String expirationDateTo,
                       @JsonProperty("date_of_expiration") String dateOfExpiration) {
    }

    record Item(String id, String title, int quantity, @JsonProperty("unit_price") BigDecimal unitPrice,
                @JsonProperty("currency_id") String currencyId) {
    }

    record Pagador(String email) {
    }

    record UrlsDeVolta(String success, String pending, String failure) {
    }

    record MeiosDePagamento(@JsonProperty("excluded_payment_types") List<Tipo> excludedPaymentTypes, int installments) {
    }

    record Tipo(String id) {
    }

    record Encerramento(boolean expires, @JsonProperty("expiration_date_to") String expirationDateTo) {
    }
}
