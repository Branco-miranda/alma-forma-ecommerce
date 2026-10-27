package br.com.loja.controller;

import br.com.loja.ConfiguracaoDeTeste;
import br.com.loja.MelhorEnvioSimulado;
import br.com.loja.TesteDeIntegracao;
import br.com.loja.service.DiasUteis;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Frete com o Melhor Envio simulado: cotação, regra da caixa, cache, falha e demora do serviço,
 * tabela de reserva, frete grátis, produto sem peso/medidas e recálculo ao criar o pedido.
 */
class FreteTest extends TesteDeIntegracao {

    private static final String ITENS_VASO = "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}]";

    private long vaso;          // EM_ESTOQUE, R$ 44,90, 2 prontas; embalagem 300 g, 20 × 15 × 10 cm
    private long plaquinha;     // SOB_ENCOMENDA (3 dias), R$ 24,90; mesma embalagem

    @BeforeEach
    void montarCatalogo() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "5000");
        vaso = criarProduto("Vaso canelado", "44.90");
        long peca = adicionarPeca(vaso, "Vaso", 1, 180, "60", "90", "90", "110");
        long terracota = criarVariante(vaso, "Terracota", "VASO-TC", peca, filamento);
        produzir(terracota, 2);
        publicar(vaso);

        plaquinha = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Plaquinha de pet", "24.90", "SOB_ENCOMENDA", 3, null, 0, "0")), "$.id");
        criarVariante(plaquinha, "Rosa", "PLACA-RS");
        publicar(plaquinha);
    }

    // ---------- Cotação no Melhor Envio ----------

    @Test
    void cotaNoMelhorEnvioComOPacoteDaRegraEPrazoDeProducaoMaisFrete() throws Exception {
        cotar("01001-000", """
                [{"sku": "VASO-TC", "quantidade": 2}, {"sku": "PLACA-RS", "quantidade": 1}]""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("MELHOR_ENVIO"))
                .andExpect(jsonPath("$.aviso").doesNotExist())
                .andExpect(jsonPath("$.subtotal").value(114.7))
                .andExpect(jsonPath("$.prazoProducaoDias").value(3)) // o sob encomenda é o maior
                // O serviço que "não atende o trecho" (com error) fica de fora; mais barato primeiro.
                .andExpect(jsonPath("$.opcoes", hasSize(2)))
                .andExpect(jsonPath("$.opcoes[0].codigo").value("me-1"))
                .andExpect(jsonPath("$.opcoes[0].servico").value("Correios PAC"))
                .andExpect(jsonPath("$.opcoes[0].preco").value(25.0))
                .andExpect(jsonPath("$.opcoes[0].prazoFreteDias").value(7))
                .andExpect(jsonPath("$.opcoes[0].prazoTotalDias").value(10))
                .andExpect(jsonPath("$.opcoes[0].dataEstimadaEntrega").value(diasUteisDeHoje(10).toString()))
                .andExpect(jsonPath("$.opcoes[0].total").value(139.7))
                // custom_price e custom_delivery_time têm prioridade sobre price e delivery_time.
                .andExpect(jsonPath("$.opcoes[1].servico").value("Correios SEDEX"))
                .andExpect(jsonPath("$.opcoes[1].preco").value(41.9))
                .andExpect(jsonPath("$.opcoes[1].prazoFreteDias").value(3));

        MelhorEnvioSimulado.Requisicao enviada = MELHOR_ENVIO.recebidas().getFirst();
        assertThat(enviada.metodo()).isEqualTo("POST");
        assertThat(enviada.caminho()).isEqualTo("/api/v2/me/shipment/calculate");
        assertThat(enviada.autorizacao()).isEqualTo("Bearer token-de-teste");
        assertThat(enviada.userAgent()).isEqualTo("Alma Forma (dev@teste.local)");
        // Pesos somados (3 × 300 g) e caixa empilhada: 20 × 15 × (3 × 10) → 30 × 20 × 15 cm; seguro = produtos.
        assertThat(JsonPath.<String>read(enviada.corpo(), "$.from.postal_code")).isEqualTo("13560000");
        assertThat(JsonPath.<String>read(enviada.corpo(), "$.to.postal_code")).isEqualTo("01001000");
        assertThat(JsonPath.<Double>read(enviada.corpo(), "$.products[0].weight")).isEqualTo(0.9);
        assertThat(JsonPath.<Double>read(enviada.corpo(), "$.products[0].length")).isEqualTo(30.0);
        assertThat(JsonPath.<Double>read(enviada.corpo(), "$.products[0].width")).isEqualTo(20.0);
        assertThat(JsonPath.<Double>read(enviada.corpo(), "$.products[0].height")).isEqualTo(15.0);
        assertThat(JsonPath.<Double>read(enviada.corpo(), "$.products[0].insurance_value")).isEqualTo(114.7);
        assertThat(JsonPath.<Integer>read(enviada.corpo(), "$.products[0].quantity")).isEqualTo(1);
    }

    @Test
    void reaproveitaACotacaoDoMesmoCepEPacote() throws Exception {
        cotar("01001-000", ITENS_VASO).andExpect(status().isOk());
        cotar("01001000", ITENS_VASO).andExpect(status().isOk());
        assertThat(MELHOR_ENVIO.recebidas()).hasSize(1);

        // Outro CEP ou outro pacote (mais peso) consultam de novo.
        cotar("20040-002", ITENS_VASO).andExpect(status().isOk());
        cotar("01001-000", "[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]").andExpect(status().isOk());
        assertThat(MELHOR_ENVIO.recebidas()).hasSize(3);
    }

    @Test
    void validaCepEItensDaCotacao() throws Exception {
        cotar("123", ITENS_VASO)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cep").exists());
        cotar("01001-000", "[{\"sku\": \"NAO-EXISTE\", \"quantidade\": 1}]")
                .andExpect(status().isConflict());
        // Rota pública, mas como todo POST exige o token CSRF.
        mockMvc.perform(post("/api/frete/cotar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cep\": \"01001000\", \"itens\": " + ITENS_VASO + "}"))
                .andExpect(status().isForbidden());
    }

    // ---------- Falha do serviço e tabela de reserva ----------

    @Test
    void servicoForaDoArUsaATabelaDeReservaDaRegiaoComAvisoAmigavel() throws Exception {
        jdbcTemplate.update("UPDATE frete_reserva SET valor = 32.00, prazo_dias = 9 WHERE regiao = 'SUL'");
        MELHOR_ENVIO.responder(500, "{\"message\": \"Server Error\"}");

        cotar("90010-000", ITENS_VASO) // Porto Alegre: região Sul
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("TABELA_RESERVA"))
                .andExpect(jsonPath("$.aviso", containsString("Não conseguimos consultar as transportadoras")))
                .andExpect(jsonPath("$.opcoes", hasSize(1)))
                .andExpect(jsonPath("$.opcoes[0].codigo").value("reserva"))
                .andExpect(jsonPath("$.opcoes[0].servico").value("Entrega padrão"))
                .andExpect(jsonPath("$.opcoes[0].preco").value(32.0))
                .andExpect(jsonPath("$.opcoes[0].prazoTotalDias").value(10)); // 1 de preparo + 9

        // Falha não fica no cache: quando o serviço volta, a próxima cotação já usa o Melhor Envio.
        MELHOR_ENVIO.reiniciar();
        cotar("90010-000", ITENS_VASO).andExpect(jsonPath("$.origem").value("MELHOR_ENVIO"));
    }

    @Test
    void servicoLentoCaiNoTempoLimiteEUsaAReserva() throws Exception {
        MELHOR_ENVIO.demorar(Duration.ofSeconds(4)); // o limite de teste é 1 s

        long inicio = System.nanoTime();
        cotar("01001-000", ITENS_VASO)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("TABELA_RESERVA"))
                .andExpect(jsonPath("$.opcoes[0].preco").value(25.0));
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    void tokenRecusadoOuNenhumaTransportadoraParaOCepTambemUsamAReserva() throws Exception {
        MELHOR_ENVIO.responder(401, "{\"message\": \"Unauthenticated.\"}");
        cotar("01001-000", ITENS_VASO).andExpect(jsonPath("$.origem").value("TABELA_RESERVA"));

        MELHOR_ENVIO.responder(200, """
                [{"id": 1, "name": "PAC", "error": "Transportadora não atende este trecho.", "company": {"name": "Correios"}}]""");
        cotar("69900-000", ITENS_VASO) // Rio Branco: região Norte
                .andExpect(jsonPath("$.origem").value("TABELA_RESERVA"))
                .andExpect(jsonPath("$.opcoes[0].codigo").value("reserva"));
    }

    // ---------- Produto sem peso ou medidas ----------

    @Test
    void produtoSemPesoOuMedidasERecusadoNaCotacaoENoPedido() throws Exception {
        jdbcTemplate.update("UPDATE produtos SET embalagem_altura_cm = NULL WHERE id = ?", vaso);

        cotar("01001-000", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}, {\"sku\": \"VASO-TC\", \"quantidade\": 1}]")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("\"Vaso canelado\"")))
                .andExpect(jsonPath("$.erro", containsString("peso ou as medidas da embalagem")));
        criarPedido("ana@exemplo.com", ITENS_VASO, "me-1").andExpect(status().isBadRequest());

        assertThat(MELHOR_ENVIO.recebidas()).isEmpty(); // nem chegou a consultar
        assertThat(estoqueDoVaso()).isEqualTo(2);       // nada reservado
        mockMvc.perform(get("/api/admin/produtos/{id}", vaso).with(ADMIN))
                .andExpect(jsonPath("$.avisos", hasItem(containsString("Faltam o peso ou as medidas da embalagem"))));
    }

    @Test
    void cadastroDoProdutoValidaPesoEMedidas() throws Exception {
        String json = produtoJson("Vaso canelado", "44.90", "EM_ESTOQUE", null, null, 0, "0")
                .replace("\"pesoEmbaladoGramas\": 300", "\"pesoEmbaladoGramas\": 0")
                .replace("\"embalagemAlturaCm\": 10", "\"embalagemAlturaCm\": 10.25");
        mockMvc.perform(put("/api/admin/produtos/{id}", vaso).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.pesoEmbaladoGramas").exists())
                .andExpect(jsonPath("$.campos.embalagemAlturaCm").exists());
    }

    // ---------- Frete grátis ----------

    @Test
    void freteGratisDesligadoPorPadraoELigadoSoNaOpcaoMaisBarataAcimaDoValor() throws Exception {
        cotar("01001-000", ITENS_VASO).andExpect(jsonPath("$.opcoes[0].gratis").value(false))
                .andExpect(jsonPath("$.freteGratisAcima").doesNotExist());

        jdbcTemplate.update("UPDATE configuracoes SET frete_gratis_ativo = true, frete_gratis_acima = 80.00");
        // Abaixo do valor (R$ 44,90): paga.
        cotar("01001-000", ITENS_VASO)
                .andExpect(jsonPath("$.freteGratisAcima").value(80.0))
                .andExpect(jsonPath("$.opcoes[0].preco").value(25.0));
        // A partir do valor (R$ 89,80): PAC grátis, SEDEX continua pago.
        cotar("01001-000", "[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]")
                .andExpect(jsonPath("$.opcoes[0].servico").value("Correios PAC"))
                .andExpect(jsonPath("$.opcoes[0].gratis").value(true))
                .andExpect(jsonPath("$.opcoes[0].preco").value(0.0))
                .andExpect(jsonPath("$.opcoes[0].total").value(89.8))
                .andExpect(jsonPath("$.opcoes[1].gratis").value(false))
                .andExpect(jsonPath("$.opcoes[1].preco").value(41.9));

        // Vale também para a tabela de reserva.
        MELHOR_ENVIO.responder(500, "{}");
        cotar("40010-000", "[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]")
                .andExpect(jsonPath("$.origem").value("TABELA_RESERVA"))
                .andExpect(jsonPath("$.opcoes[0].gratis").value(true));
    }

    // ---------- Pedido ----------

    @Test
    void pedidoRecalculaNoServidorOFreteEscolhidoEGuardaServicoEPacote() throws Exception {
        // "freteValor" adulterado no corpo é ignorado.
        String token = token(criarPedido("ana@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]",
                "me-2\", \"freteValor\": 0.01, \"x\": \""));

        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.freteValor").value(41.9))
                .andExpect(jsonPath("$.freteServico").value("Correios SEDEX"))
                .andExpect(jsonPath("$.total").value(66.8)) // 24,90 + 41,90
                .andExpect(jsonPath("$.fretePrazoDias").value(3))
                .andExpect(jsonPath("$.dataEstimadaEntrega").value(diasUteisDeHoje(6).toString())); // 3 + 3
        mockMvc.perform(get("/api/admin/pedidos/1").with(ADMIN))
                .andExpect(jsonPath("$.frete.servico").value("Correios SEDEX"))
                .andExpect(jsonPath("$.frete.codigo").value("me-2"))
                .andExpect(jsonPath("$.frete.origem").value("MELHOR_ENVIO"))
                .andExpect(jsonPath("$.frete.pacote.pesoGramas").value(300))
                .andExpect(jsonPath("$.frete.pacote.comprimentoCm").value(20.0))
                .andExpect(jsonPath("$.frete.pacote.alturaCm").value(10.0));
    }

    @Test
    void opcaoDeFreteInexistenteRecusaOPedidoSemReservarNada() throws Exception {
        criarPedido("ana@exemplo.com", ITENS_VASO, "me-99")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("opção de frete escolhida não está mais disponível")));
        criarPedido("ana@exemplo.com", ITENS_VASO, "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.freteOpcao").exists());
        assertThat(estoqueDoVaso()).isEqualTo(2);
    }

    @Test
    void servicoQueCaiDepoisDaCotacaoNaoTravaOCheckout() throws Exception {
        cotar("01001-000", ITENS_VASO).andExpect(jsonPath("$.origem").value("MELHOR_ENVIO"));
        MELHOR_ENVIO.responder(503, "{}");

        // A cotação ainda está no cache: o pedido sai com o PAC escolhido.
        criarPedido("ana@exemplo.com", ITENS_VASO, "me-1").andExpect(status().isCreated());

        // Outro CEP (sem cache): o PAC não existe mais. 409; o checkout cota de novo, o cliente escolhe a
        // reserva e o pedido sai.
        String outroCep = ConfiguracaoDeTeste.CEP_FORA_DO_AR;
        criarPedido("bia@exemplo.com", ITENS_VASO, "me-1", outroCep).andExpect(status().isConflict());
        criarPedido("bia@exemplo.com", ITENS_VASO, "reserva", outroCep).andExpect(status().isCreated());
        mockMvc.perform(get("/api/admin/pedidos/2").with(ADMIN))
                .andExpect(jsonPath("$.freteValor").value(25.0))
                .andExpect(jsonPath("$.frete.origem").value("TABELA_RESERVA"))
                .andExpect(jsonPath("$.frete.servico").value("Entrega padrão"));
    }

    // ---------- Configurações ----------

    @Test
    void configuracoesSalvamFreteGratisETabelaDeReserva() throws Exception {
        String json = ComposicaoProdutoTest.configuracaoJson("180", "1.50", "20.00", "10", "6", "5", "30")
                .replace("\"freteGratisAtivo\": false, \"freteGratisAcima\": 200.00",
                        "\"freteGratisAtivo\": true, \"freteGratisAcima\": 150.00")
                .replace("{\"regiao\": \"NORTE\", \"valor\": 25.00, \"prazoDias\": 7}",
                        "{\"regiao\": \"NORTE\", \"valor\": 49.90, \"prazoDias\": 15}");
        mockMvc.perform(put("/api/admin/configuracoes").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.freteGratisAtivo").value(true))
                .andExpect(jsonPath("$.freteGratisAcima").value(150.0))
                .andExpect(jsonPath("$.freteReserva", hasSize(5)))
                .andExpect(jsonPath("$.freteReserva[4].regiao").value("NORTE"))
                .andExpect(jsonPath("$.freteReserva[4].nomeRegiao").value("Norte"))
                .andExpect(jsonPath("$.freteReserva[4].valor").value(49.9))
                .andExpect(jsonPath("$.freteReserva[4].prazoDias").value(15));

        // Região repetida (e outra faltando) é recusada.
        String repetida = json.replace("\"regiao\": \"SUL\"", "\"regiao\": \"SUDESTE\"");
        mockMvc.perform(put("/api/admin/configuracoes").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(repetida))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.freteReserva").exists());
    }

    // ---------- Apoio ----------

    private ResultActions cotar(String cep, String itensJson) throws Exception {
        return mockMvc.perform(post("/api/frete/cotar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"cep\": \"" + cep + "\", \"itens\": " + itensJson + "}"));
    }

    private ResultActions criarPedido(String email, String itensJson, String freteOpcao) throws Exception {
        return criarPedido(email, itensJson, freteOpcao, ConfiguracaoDeTeste.CEP_SE);
    }

    private ResultActions criarPedido(String email, String itensJson, String freteOpcao, String cep) throws Exception {
        return mockMvc.perform(post("/api/pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"itens": %s,
                         "cliente": {"nome": "Ana Cliente", "email": "%s", "whatsapp": "(11) 91234-5678"},
                         "endereco": {"cep": "%s", "logradouro": "Rua das Flores", "numero": "100",
                                      "bairro": "Centro", "cidade": "São Paulo", "uf": "SP"},
                         "freteOpcao": "%s", "metodoPagamento": "PIX"}
                        """.formatted(itensJson, email, cep, freteOpcao)));
    }

    private static String token(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    private int estoqueDoVaso() throws Exception {
        String produto = mockMvc.perform(get("/api/admin/produtos/{id}", vaso).with(ADMIN))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(produto, "$.variantes[0].estoque")).intValue();
    }

    private static LocalDate diasUteisDeHoje(int dias) {
        return DiasUteis.somar(LocalDate.now(ZoneId.of("America/Sao_Paulo")), dias);
    }
}
