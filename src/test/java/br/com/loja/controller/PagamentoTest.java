package br.com.loja.controller;

import br.com.loja.ConfiguracaoDeTeste;
import br.com.loja.MercadoPagoSimulado;
import br.com.loja.TesteDeIntegracao;
import br.com.loja.service.PedidoService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pagamento com o Mercado Pago simulado: página de pagamento (Pix e cartão, nunca boleto), webhook com
 * assinatura, idempotência, conferência na API, valor divergente, pagamento depois do cancelamento,
 * reembolso registrado à mão e sinal de encomenda.
 */
class PagamentoTest extends TesteDeIntegracao {

    /** O mesmo valor de loja.pagamentos.mercado-pago.webhook-secret do application-test.properties. */
    private static final String SEGREDO = "segredo-de-teste";
    /** 1 vaso (R$ 44,90) + 1 plaquinha sob encomenda (R$ 24,90) + PAC (R$ 25,00). */
    private static final String TOTAL = "94.80";

    @Autowired
    private PedidoService pedidoService;

    private long vaso;

    @BeforeEach
    void montarCatalogo() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "5000");
        vaso = criarProduto("Vaso canelado", "44.90");
        long peca = adicionarPeca(vaso, "Vaso", 1, 180, "60", "90", "90", "110");
        long terracota = criarVariante(vaso, "Terracota", "VASO-TC", peca, filamento);
        produzir(terracota, 2);
        publicar(vaso);

        long plaquinha = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Plaquinha de pet", "24.90", "SOB_ENCOMENDA", 3, null, 0, "0")), "$.id");
        criarVariante(plaquinha, "Rosa", "PLACA-RS");
        publicar(plaquinha);
    }

    // ---------- Página de pagamento ----------

    @Test
    void criarPedidoAbreAPaginaDoMercadoPagoSoComPixESemBoleto() throws Exception {
        String resposta = criarPedido("PIX")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.urlPagamento", startsWith("https://sandbox.mercadopago.com.br/")))
                .andExpect(jsonPath("$.avisoPagamento").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(resposta, "$.token");

        MercadoPagoSimulado.Requisicao criacao = ultimaPreferencia();
        assertThat(criacao.autorizacao()).isEqualTo("Bearer TEST-token-de-teste");
        String referencia = referencia(token);
        assertThat(criacao.idempotencia()).isEqualTo(referencia);
        String corpo = criacao.corpo();
        assertThat(decimal(corpo, "$.items[0].unit_price")).isEqualByComparingTo(TOTAL);
        assertThat((String) JsonPath.read(corpo, "$.items[0].currency_id")).isEqualTo("BRL");
        assertThat((String) JsonPath.read(corpo, "$.external_reference")).isEqualTo(referencia);
        assertThat((String) JsonPath.read(corpo, "$.notification_url")).isEqualTo("https://loja.teste/api/pagamentos/webhook");
        assertThat((String) JsonPath.read(corpo, "$.back_urls.success")).isEqualTo("https://loja.teste/pedido.html?token=" + token);
        assertThat((String) JsonPath.read(corpo, "$.auto_return")).isEqualTo("approved");
        assertThat(tiposExcluidos(corpo))
                .contains("ticket", "atm", "credit_card", "debit_card")
                .doesNotContain("bank_transfer");
        assertThat((Boolean) JsonPath.read(corpo, "$.expires")).isTrue();
        assertThat((String) JsonPath.read(corpo, "$.date_of_expiration")).isNotBlank();
        // Nada do pedido além do e-mail (pré-preenche a página): sem nome, endereço ou WhatsApp.
        assertThat(corpo).doesNotContain("Ana Cliente", "Rua das Flores", "91234");

        // Só ID, status e valor ficam guardados.
        Map<String, Object> cobranca = jdbcTemplate.queryForMap("SELECT * FROM cobrancas");
        assertThat(cobranca.get("status")).isEqualTo("PENDENTE");
        assertThat(cobranca.get("metodo")).isEqualTo("PIX");
        assertThat((BigDecimal) cobranca.get("valor")).isEqualByComparingTo(TOTAL);
        assertThat(cobranca.get("checkout_id")).isEqualTo("pref-1");

        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.podePagar").value(true))
                .andExpect(jsonPath("$.pagamento.metodo").value("PIX"))
                .andExpect(jsonPath("$.pagamento.status").value("PENDENTE"))
                .andExpect(jsonPath("$.pagamento.pagamentoId").doesNotExist())
                .andExpect(jsonPath("$.pagamento.referencia").doesNotExist());
    }

    @Test
    void cartaoTiraPixEBoletoRespeitaAsParcelasEEncerraAPaginaDoPix() throws Exception {
        jdbcTemplate.update("UPDATE configuracoes SET parcelas_maximas = 3");
        String token = token(criarPedido("PIX"));

        String url = JsonPath.read(pagar(token, "CARTAO").andExpect(status().isOk())
                .andExpect(jsonPath("$.metodo").value("CARTAO"))
                .andExpect(jsonPath("$.valor").value(94.8))
                .andReturn().getResponse().getContentAsString(), "$.url");
        assertThat(url).contains("pref-2");
        String corpo = ultimaPreferencia().corpo();
        assertThat(tiposExcluidos(corpo))
                .contains("ticket", "atm", "bank_transfer")
                .doesNotContain("credit_card", "debit_card");
        assertThat((Integer) JsonPath.read(corpo, "$.payment_methods.installments")).isEqualTo(3);
        assertThat(corpo).doesNotContain("date_of_expiration");

        // A página do Pix foi cancelada e encerrada no Mercado Pago (só uma pode ser paga).
        assertThat(jdbcTemplate.queryForList("SELECT status FROM cobrancas ORDER BY id", String.class))
                .containsExactly("CANCELADA", "PENDENTE");
        assertThat(MERCADO_PAGO.recebidas("PUT", "/checkout/preferences/pref-1")).hasSize(1);

        // Clicar de novo reaproveita a mesma página (não cria outra no Mercado Pago).
        pagar(token, "CARTAO").andExpect(status().isOk()).andExpect(jsonPath("$.url").value(url));
        assertThat(MERCADO_PAGO.recebidas("POST", "/checkout/preferences")).hasSize(2);
    }

    @Test
    void falhaAoAbrirAPaginaNaoImpedeOPedidoEOClienteTentaDeNovo() throws Exception {
        MERCADO_PAGO.falharPreferencias(500);
        String resposta = criarPedido("PIX")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.urlPagamento").doesNotExist())
                .andExpect(jsonPath("$.avisoPagamento", containsString("não conseguimos abrir o pagamento")))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(resposta, "$.token");
        assertThat(contar("SELECT count(*) FROM cobrancas")).isZero(); // tentativa sem página não conta
        assertThat(contar("SELECT estoque FROM variantes WHERE sku = 'VASO-TC'")).isEqualTo(1); // reserva feita

        pagar(token, "PIX").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.erro", containsString("Não conseguimos abrir o pagamento agora")));

        MERCADO_PAGO.falharPreferencias(201);
        pagar(token, "PIX").andExpect(status().isOk());
        assertThat(contar("SELECT count(*) FROM cobrancas")).isEqualTo(1);
    }

    // ---------- Webhook ----------

    @Test
    void pagamentoAprovadoLevaOPedidoAPagoEOItemSobEncomendaAFila() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "approved", "accredited", TOTAL);

        webhook("1001").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/pedidos/{id}", idDoPedido()).with(ADMIN))
                .andExpect(jsonPath("$.status").value("PAGO"))
                .andExpect(jsonPath("$.historico[-1].autor").value("sistema"))
                .andExpect(jsonPath("$.historico[-1].observacao").value("Pagamento por Pix aprovado no Mercado Pago."))
                .andExpect(jsonPath("$.cobrancas[0].status").value("APROVADA"))
                .andExpect(jsonPath("$.cobrancas[0].pagamentoId").value("1001"))
                .andExpect(jsonPath("$.cobrancas[0].alerta").doesNotExist());
        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].origem").value("PEDIDO"));
        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.status").value("PAGO"))
                .andExpect(jsonPath("$.podePagar").value(false))
                .andExpect(jsonPath("$.pagamento").doesNotExist());
        // O status veio da API do Mercado Pago, não do aviso.
        assertThat(MERCADO_PAGO.recebidas("GET", "/v1/payments/1001")).hasSize(1);
    }

    @Test
    void webhookRepetidoNaoRepeteOsEfeitos() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "approved", "accredited", TOTAL);

        for (int i = 0; i < 3; i++) {
            webhook("1001").andExpect(status().isOk());
        }

        assertThat(contar("SELECT count(*) FROM pedidos_historico WHERE status = 'PAGO'")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM fila_producao")).isEqualTo(1);
        assertThat(contar("SELECT coalesce(sum(quantidade), 0) FROM funil_contagens WHERE etapa = 'PEDIDO_PAGO'")).isEqualTo(1);
    }

    @Test
    void assinaturaInvalidaERecusadaSemConsultarNemMudarNada() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "approved", "accredited", TOTAL);
        String ts = String.valueOf(Instant.now().getEpochSecond());

        // Segredo errado.
        webhook("1001", "x-request-1", "ts=" + ts + ",v1=" + assinar("1001", "x-request-1", ts, "outro-segredo"))
                .andExpect(status().isUnauthorized());
        // Assinatura de outro pagamento (data.id trocado na URL).
        webhook("1001", "x-request-1", "ts=" + ts + ",v1=" + assinar("2002", "x-request-1", ts, SEGREDO))
                .andExpect(status().isUnauthorized());
        // Sem assinatura.
        mockMvc.perform(post("/api/pagamentos/webhook").param("data.id", "1001").param("type", "payment")
                        .contentType(MediaType.APPLICATION_JSON).content(corpoWebhook("1001")))
                .andExpect(status().isUnauthorized());

        assertThat(MERCADO_PAGO.recebidas("GET", "/v1/payments")).isEmpty();
        mockMvc.perform(get("/api/pedidos/{token}", token)).andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));
    }

    @Test
    void avisoQueNaoEDePagamentoEIgnorado() throws Exception {
        criarPedido("PIX").andExpect(status().isCreated());
        String ts = String.valueOf(Instant.now().getEpochSecond());
        mockMvc.perform(post("/api/pagamentos/webhook").param("data.id", "777").param("type", "topic_merchant_order_wh")
                        .header("x-request-id", "r-1").header("x-signature", "ts=" + ts + ",v1=" + assinar("777", "r-1", ts, SEGREDO))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"topic_merchant_order_wh\"}"))
                .andExpect(status().isOk());
        assertThat(MERCADO_PAGO.recebidas("GET", "/v1/payments")).isEmpty();
    }

    @Test
    void gatewayForaDoArNoWebhookResponde503ParaOAvisoSerReenviado() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "approved", "accredited", TOTAL);
        MERCADO_PAGO.falharPagamentos(500);

        webhook("1001").andExpect(status().isServiceUnavailable());
        mockMvc.perform(get("/api/pedidos/{token}", token)).andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));

        // Quando o Mercado Pago reenvia (e a API voltou), o pedido é pago.
        MERCADO_PAGO.falharPagamentos(200);
        webhook("1001").andExpect(status().isOk());
        mockMvc.perform(get("/api/pedidos/{token}", token)).andExpect(jsonPath("$.status").value("PAGO"));
    }

    // ---------- Recusa, expiração e valor divergente ----------

    @Test
    void pagamentoRecusadoMantemOPedidoAguardandoEOClienteTentaDeNovo() throws Exception {
        String token = token(criarPedido("PIX"));
        String referencia = referencia(token);
        MERCADO_PAGO.pagamento("1001", referencia, "rejected", "cc_rejected_insufficient_amount", TOTAL);

        webhook("1001").andExpect(status().isOk());

        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.podePagar").value(true))
                .andExpect(jsonPath("$.pagamento.status").value("RECUSADA"));
        assertThat(contar("SELECT estoque FROM variantes WHERE sku = 'VASO-TC'")).isEqualTo(1); // reserva mantida

        // Nova tentativa na mesma página (o cartão recusado pode ser tentado de novo nela) e aprovada.
        pagar(token, "PIX").andExpect(status().isOk()).andExpect(jsonPath("$.url", containsString("pref-1")));
        MERCADO_PAGO.pagamento("1002", referencia, "approved", "accredited", TOTAL);
        webhook("1002").andExpect(status().isOk());
        mockMvc.perform(get("/api/pedidos/{token}", token)).andExpect(jsonPath("$.status").value("PAGO"));

        // Aviso atrasado da tentativa recusada não desfaz a aprovação.
        webhook("1001").andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM cobrancas", String.class)).isEqualTo("APROVADA");
    }

    @Test
    void pixExpiradoMantemAguardandoEAReservaExpiraNormalmente() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "cancelled", "expired", TOTAL);

        webhook("1001").andExpect(status().isOk());
        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.pagamento.status").value("EXPIRADA"));

        vencerPrazo();
        assertThat(pedidoService.expirarVencidos()).isEqualTo(1);
        mockMvc.perform(get("/api/pedidos/{token}", token)).andExpect(jsonPath("$.status").value("CANCELADO"));
        assertThat(contar("SELECT estoque FROM variantes WHERE sku = 'VASO-TC'")).isEqualTo(2);
    }

    @Test
    void valorAprovadoDiferenteDoPedidoERecusadoEAlertaOAdmin() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "approved", "accredited", "10.00");

        webhook("1001").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/pedidos/{id}", idDoPedido()).with(ADMIN))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.cobrancas[0].status").value("DIVERGENTE"))
                .andExpect(jsonPath("$.cobrancas[0].alerta", containsString("diferente do cobrado")));
        mockMvc.perform(get("/api/admin/cobrancas/alertas").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("DIVERGENTE"));
        assertThat(contar("SELECT count(*) FROM fila_producao")).isZero();
        // O cliente vê "em análise" e não pode abrir outro pagamento por cima.
        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.pagamento.status").value("EM_ANALISE"))
                .andExpect(jsonPath("$.podePagar").value(false));
        pagar(token, "PIX").andExpect(status().isConflict());
    }

    @Test
    void freteAjustadoDepoisDeAbrirAPaginaInvalidaOValorAntigo() throws Exception {
        String token = token(criarPedido("PIX"));
        String referencia = referencia(token);
        mockMvc.perform(put("/api/admin/pedidos/{id}/frete", idDoPedido()).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\": 30.00, \"prazoDias\": 7}"))
                .andExpect(status().isOk());

        // A página antiga (R$ 94,80) foi cancelada; se for paga mesmo assim, o valor não bate com o total novo.
        MERCADO_PAGO.pagamento("1001", referencia, "approved", "accredited", TOTAL);
        webhook("1001").andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM cobrancas", String.class)).isEqualTo("DIVERGENTE");
        mockMvc.perform(get("/api/pedidos/{token}", token)).andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));
    }

    // ---------- Pago depois do cancelamento e reembolso ----------

    @Test
    void pagoDepoisDoCancelamentoFicaRegistradoComAlertaEOReembolsoERegistradoAMao() throws Exception {
        String token = token(criarPedido("PIX"));
        String referencia = referencia(token);
        vencerPrazo();
        pedidoService.expirarVencidos();
        // A página foi cancelada e encerrada no Mercado Pago.
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM cobrancas", String.class)).isEqualTo("CANCELADA");
        assertThat(MERCADO_PAGO.recebidas("PUT", "/checkout/preferences/pref-1")).hasSize(1);

        MERCADO_PAGO.pagamento("1001", referencia, "approved", "accredited", TOTAL);
        webhook("1001").andExpect(status().isOk());

        long cobranca = contar("SELECT id FROM cobrancas");
        mockMvc.perform(get("/api/admin/pedidos/{id}", idDoPedido()).with(ADMIN))
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.cobrancas[0].status").value("APROVADA"))
                .andExpect(jsonPath("$.cobrancas[0].alerta", containsString("o pedido está cancelado")))
                .andExpect(jsonPath("$.cobrancas[0].podeRegistrarReembolso").value(true));
        mockMvc.perform(get("/api/admin/cobrancas/alertas").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].pedidoId").value((int) idDoPedido()));

        // Valor acima do pago e reembolso sem login são recusados.
        reembolsar(cobranca, "100.00").andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.valor").exists());
        mockMvc.perform(post("/api/admin/cobrancas/{id}/reembolso", cobranca).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\": 1, \"observacao\": \"x\"}"))
                .andExpect(status().isUnauthorized());

        reembolsar(cobranca, TOTAL).andExpect(status().isNoContent());
        reembolsar(cobranca, TOTAL).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro", containsString("já foi registrado")));
        mockMvc.perform(get("/api/admin/pedidos/{id}", idDoPedido()).with(ADMIN))
                .andExpect(jsonPath("$.cobrancas[0].status").value("REEMBOLSADA"))
                .andExpect(jsonPath("$.cobrancas[0].reembolso.valor").value(94.8))
                .andExpect(jsonPath("$.cobrancas[0].reembolso.autor").value("admin@teste.local"))
                .andExpect(jsonPath("$.cobrancas[0].alerta").doesNotExist());
        mockMvc.perform(get("/api/admin/cobrancas/alertas").with(ADMIN)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void reembolsoSoDeCobrancaPaga() throws Exception {
        criarPedido("PIX").andExpect(status().isCreated());
        reembolsar(contar("SELECT id FROM cobrancas"), "10.00")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("cobrança paga")));
    }

    // ---------- Volta do cliente ----------

    @Test
    void voltaDoClienteConfereOPagamentoNaApiDoMercadoPago() throws Exception {
        String token = token(criarPedido("PIX"));
        MERCADO_PAGO.pagamento("1001", referencia(token), "pending", "pending_waiting_transfer", TOTAL);

        // Volta com payment_id na URL: o status vem da API (pendente), não da URL.
        conferir(token, "{\"pagamentoId\": \"1001\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.pagamento.status").value("PENDENTE"));

        // Pagou o Pix no banco e clicou em "Já paguei": confere o último pagamento conhecido.
        MERCADO_PAGO.pagamento("1001", referencia(token), "approved", "accredited", TOTAL);
        conferir(token, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAGO"));

        // Exige o token CSRF, como todo POST da vitrine.
        mockMvc.perform(post("/api/pedidos/{token}/pagamento/conferir", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void pagamentoDeOutroPedidoNaoPagaEstePedido() throws Exception {
        String primeiro = token(criarPedido("PIX", "ana@exemplo.com"));
        String segundo = token(criarPedido("PIX", "bia@exemplo.com"));
        MERCADO_PAGO.pagamento("1001", referencia(primeiro), "approved", "accredited", "69.90");

        // O pagamento 1001 é do primeiro pedido: conferir no segundo não aplica nada.
        conferir(segundo, "{\"pagamentoId\": \"1001\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));
        assertThat(jdbcTemplate.queryForList("SELECT status FROM cobrancas ORDER BY id", String.class))
                .containsExactly("PENDENTE", "PENDENTE");
        conferir(segundo, "{\"pagamentoId\": \"abc\"}").andExpect(status().isBadRequest());
    }

    // ---------- Sinal da encomenda ----------

    @Test
    void sinalDaEncomendaUsaOMesmoMecanismo() throws Exception {
        String token = JsonPath.read(mockMvc.perform(multipart("/api/encomendas")
                        .param("nome", "Ana Cliente").param("email", "ana@exemplo.com").param("whatsapp", "(11) 91234-5678")
                        .param("descricao", "Um vaso no formato do meu gato").with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
        long id = idDe(mockMvc.perform(get("/api/admin/encomendas").with(ADMIN)).andReturn().getResponse().getContentAsString(),
                "$.conteudo[0].id");
        mockMvc.perform(put("/api/admin/encomendas/{id}/orcamento", id).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"valorTotal": 150.00, "percentualSinal": 40, "prazoDias": 10, "validadeDias": 5}"""))
                .andExpect(status().isOk());

        // Antes de aprovar, não há sinal para pagar.
        mockMvc.perform(post("/api/encomendas/{token}/pagamento", token).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"metodo\": \"PIX\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf()))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_SINAL"))
                .andExpect(jsonPath("$.podePagarSinal").value(true));
        mockMvc.perform(post("/api/encomendas/{token}/pagamento", token).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"metodo\": \"PIX\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valor").value(60.0));
        String corpo = ultimaPreferencia().corpo();
        assertThat(decimal(corpo, "$.items[0].unit_price")).isEqualByComparingTo("60.00"); // 40% de 150
        assertThat((String) JsonPath.read(corpo, "$.back_urls.success")).isEqualTo("https://loja.teste/acompanhar.html?token=" + token);

        String referencia = jdbcTemplate.queryForObject("SELECT referencia FROM cobrancas WHERE encomenda_id = ?", String.class, id);
        MERCADO_PAGO.pagamento("3003", referencia, "approved", "accredited", "60.00");
        webhook("3003").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/encomendas/{id}", id).with(ADMIN))
                .andExpect(jsonPath("$.status").value("NA_FILA"))
                .andExpect(jsonPath("$.historico[-2].status").value("SINAL_PAGO"))
                .andExpect(jsonPath("$.historico[-2].autor").value("sistema"))
                .andExpect(jsonPath("$.historico[-2].observacao").value("Sinal por Pix aprovado no Mercado Pago."))
                .andExpect(jsonPath("$.cobrancas[0].status").value("APROVADA"));
        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].origem").value("ENCOMENDA"));
        mockMvc.perform(get("/api/encomendas/{token}", token))
                .andExpect(jsonPath("$.podePagarSinal").value(false))
                .andExpect(jsonPath("$.pagamento").doesNotExist());
    }

    // ---------- Apoio ----------

    private ResultActions criarPedido(String metodo) throws Exception {
        return criarPedido(metodo, "ana@exemplo.com");
    }

    /** 1 vaso + 1 plaquinha para o primeiro e-mail; só 1 vaso (R$ 69,90) para os outros. */
    private ResultActions criarPedido(String metodo, String email) throws Exception {
        String itens = email.startsWith("ana") ? "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}, {\"sku\": \"PLACA-RS\", \"quantidade\": 1}]"
                : "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}]";
        return mockMvc.perform(post("/api/pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"itens": %s,
                         "cliente": {"nome": "Ana Cliente", "email": "%s", "whatsapp": "(11) 91234-5678"},
                         "endereco": {"cep": "%s", "logradouro": "Rua das Flores", "numero": "100",
                                      "bairro": "Centro", "cidade": "São Paulo", "uf": "SP"},
                         "freteOpcao": "me-1", "metodoPagamento": "%s"}
                        """.formatted(itens, email, ConfiguracaoDeTeste.CEP_SE, metodo)));
    }

    private static String token(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    private ResultActions pagar(String token, String metodo) throws Exception {
        return mockMvc.perform(post("/api/pedidos/{token}/pagamento", token).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"metodo\": \"" + metodo + "\"}"));
    }

    private ResultActions conferir(String token, String corpo) throws Exception {
        return mockMvc.perform(post("/api/pedidos/{token}/pagamento/conferir", token).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions reembolsar(long cobranca, String valor) throws Exception {
        return mockMvc.perform(post("/api/admin/cobrancas/{id}/reembolso", cobranca).with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"valor\": " + valor + ", \"observacao\": \"Pago depois do prazo; devolvido no Mercado Pago.\"}"));
    }

    /** Webhook como o Mercado Pago manda: data.id e type na URL, assinatura e request-id nos cabeçalhos. */
    private ResultActions webhook(String pagamentoId) throws Exception {
        String requisicao = UUID.randomUUID().toString();
        String ts = String.valueOf(Instant.now().getEpochSecond());
        return webhook(pagamentoId, requisicao, "ts=" + ts + ",v1=" + assinar(pagamentoId, requisicao, ts, SEGREDO));
    }

    private ResultActions webhook(String pagamentoId, String requisicao, String assinatura) throws Exception {
        // Sem csrf(): quem chama é o Mercado Pago.
        return mockMvc.perform(post("/api/pagamentos/webhook").param("data.id", pagamentoId).param("type", "payment")
                .header("x-request-id", requisicao).header("x-signature", assinatura)
                .contentType(MediaType.APPLICATION_JSON).content(corpoWebhook(pagamentoId)));
    }

    private static String corpoWebhook(String pagamentoId) {
        return """
                {"id": 12345, "live_mode": false, "type": "payment", "action": "payment.updated",
                 "api_version": "v1", "data": {"id": "%s"}}""".formatted(pagamentoId);
    }

    /** HMAC-SHA256 de "id:...;request-id:...;ts:...;" em hexadecimal, calculado aqui (sem usar o código da aplicação). */
    private static String assinar(String id, String requisicao, String ts, String segredo) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String manifesto = "id:" + id + ";request-id:" + requisicao + ";ts:" + ts + ";";
        return HexFormat.of().formatHex(mac.doFinal(manifesto.getBytes(StandardCharsets.UTF_8)));
    }

    private MercadoPagoSimulado.Requisicao ultimaPreferencia() {
        return MERCADO_PAGO.recebidas("POST", "/checkout/preferences").getLast();
    }

    private String referencia(String token) {
        return jdbcTemplate.queryForObject("""
                SELECT c.referencia FROM cobrancas c JOIN pedidos p ON p.id = c.pedido_id
                 WHERE p.token = ? ORDER BY c.id DESC LIMIT 1""", String.class, token);
    }

    private long idDoPedido() {
        return contar("SELECT max(id) FROM pedidos");
    }

    private void vencerPrazo() {
        jdbcTemplate.update("UPDATE pedidos SET pagar_ate = now() - interval '1 minute'");
    }

    private long contar(String sql) {
        Number n = jdbcTemplate.queryForObject(sql, Number.class);
        return n == null ? 0 : n.longValue();
    }

    /** payment_methods.excluded_payment_types da preferência: os tipos de pagamento que a página NÃO oferece. */
    private static List<String> tiposExcluidos(String preferencia) {
        List<String> tipos = JsonPath.read(preferencia, "$.payment_methods.excluded_payment_types[*].id");
        return tipos;
    }

    private static BigDecimal decimal(String json, String caminho) {
        return new BigDecimal(JsonPath.read(json, caminho).toString());
    }
}
