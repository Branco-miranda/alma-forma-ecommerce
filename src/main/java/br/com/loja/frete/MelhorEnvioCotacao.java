package br.com.loja.frete;

import br.com.loja.config.FreteProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;

/**
 * Cotação no Melhor Envio (POST /api/v2/me/shipment/calculate), conforme docs.melhorenvio.com.br.
 * Manda UMA caixa (já montada pela regra de {@link Pacote#empilhar}) como um único "produto", com o
 * valor dos produtos declarado como seguro. Usa o cliente HTTP do próprio Spring com tempos limite
 * curtos: se demorar, o checkout mostra a tabela de reserva em vez de travar.
 */
@Component
public class MelhorEnvioCotacao implements CotacaoTransportadora {

    private static final Logger log = LoggerFactory.getLogger(MelhorEnvioCotacao.class);
    private static final String CAMINHO = "/api/v2/me/shipment/calculate";

    private final FreteProperties.MelhorEnvio config;
    private final RestClient cliente;
    private final String cepOrigem;

    public MelhorEnvioCotacao(FreteProperties propriedades, @Value("${loja.nome}") String nomeLoja) {
        this.config = propriedades.melhorEnvio();
        this.cepOrigem = config.cepOrigem() == null ? "" : config.cepOrigem().replaceAll("\\D", "");
        HttpClient http = HttpClient.newBuilder().connectTimeout(config.tempoConexao()).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(config.tempoResposta());
        this.cliente = RestClient.builder()
                .requestFactory(fabrica)
                .baseUrl(config.url())
                // O Melhor Envio exige o nome da aplicação e um e-mail de contato técnico no User-Agent.
                .defaultHeader(HttpHeaders.USER_AGENT, nomeLoja + " (" + (config.contato() == null ? "" : config.contato()) + ")")
                .build();
        if (config.configurado()) {
            log.info("Frete: Melhor Envio no ambiente {}.", config.sandbox() ? "SANDBOX" : "PRODUÇÃO");
        } else {
            log.warn("Frete: Melhor Envio sem token ou CEP de origem; o checkout vai usar a tabela de reserva.");
        }
    }

    @Override
    public List<ServicoCotado> cotar(String cepDestino, Pacote pacote) {
        if (!config.configurado()) {
            throw new FreteIndisponivelException("Melhor Envio não configurado.", null);
        }
        Requisicao corpo = new Requisicao(new Cep(cepOrigem), new Cep(cepDestino),
                List.of(new Produto("caixa", pacote.larguraCm(), pacote.alturaCm(), pacote.comprimentoCm(),
                        pacote.pesoKg(), pacote.valorDeclarado(), 1)),
                new Opcoes(false, false), servicos());
        JsonNode resposta;
        try {
            resposta = cliente.post().uri(CAMINHO)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.token())
                    .body(corpo)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("Melhor Envio recusou o token (401). Gere um novo token no painel e atualize MELHOR_ENVIO_TOKEN.");
            throw new FreteIndisponivelException("Token do Melhor Envio inválido.", e);
        } catch (RestClientException e) {
            log.warn("Cotação no Melhor Envio falhou: {}", e.getMessage());
            throw new FreteIndisponivelException("Melhor Envio indisponível no momento.", e);
        }
        return ler(resposta);
    }

    /**
     * A resposta é uma lista de serviços. Serviços que não atendem o trecho vêm com "error" e são
     * descartados. Usa custom_price/custom_delivery_time quando existem, como a documentação recomenda
     * (já incluem taxas, descontos e dias extras configurados na conta).
     */
    private static List<ServicoCotado> ler(JsonNode resposta) {
        List<ServicoCotado> servicos = new ArrayList<>();
        if (resposta == null) {
            return servicos;
        }
        // Com um único serviço pedido, o Melhor Envio pode devolver o objeto sem a lista em volta.
        Iterable<JsonNode> itens = resposta.isArray() ? resposta.values() : List.of(resposta);
        for (JsonNode s : itens) {
            if (!s.path("error").isMissingNode() && !s.path("error").isNull()) {
                continue;
            }
            BigDecimal preco = decimal(s.path("custom_price"), decimal(s.path("price"), null));
            int prazo = s.path("custom_delivery_time").asInt(s.path("delivery_time").asInt(-1));
            if (preco == null || preco.signum() < 0 || prazo < 0) {
                continue;
            }
            servicos.add(new ServicoCotado(s.path("id").asInt(), s.path("name").asString(""),
                    s.path("company").path("name").asString(""), preco.setScale(2, RoundingMode.HALF_UP), prazo));
        }
        return servicos;
    }

    /** O preço vem como texto ("23.45"); aceita número também. */
    private static BigDecimal decimal(JsonNode no, BigDecimal padrao) {
        if (no.isMissingNode() || no.isNull()) {
            return padrao;
        }
        try {
            return new BigDecimal(no.asString().trim());
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    private String servicos() {
        return config.servicos() == null || config.servicos().isBlank() ? null : config.servicos().replace(" ", "");
    }

    // Corpo da requisição, com os nomes de campo do Melhor Envio (medidas em cm, peso em kg, seguro em R$).
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Requisicao(Cep from, Cep to, List<Produto> products, Opcoes options, String services) {
    }

    record Cep(@JsonProperty("postal_code") String postalCode) {
    }

    record Produto(String id, BigDecimal width, BigDecimal height, BigDecimal length, BigDecimal weight,
                   @JsonProperty("insurance_value") BigDecimal insuranceValue, int quantity) {
    }

    record Opcoes(boolean receipt, @JsonProperty("own_hand") boolean ownHand) {
    }
}
