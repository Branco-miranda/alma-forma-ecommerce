package br.com.loja.controller;

import br.com.loja.ConfiguracaoDeTeste;
import br.com.loja.TesteDeIntegracao;
import br.com.loja.service.DiasUteis;
import br.com.loja.service.PedidoService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checkout e pedidos: reserva de estoque, expiração, concorrência, preços, transições e privacidade. */
class PedidoTest extends TesteDeIntegracao {

    @Autowired
    private PedidoService pedidoService;

    private long vaso;          // EM_ESTOQUE, R$ 44,90, 2 peças prontas de VASO-TC
    private long plaquinha;     // SOB_ENCOMENDA, R$ 24,90, 3 dias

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

    // ---------- Criação, preço e reserva ----------

    @Test
    void criaPedidoRecalculandoPrecoNoServidorEReservandoEstoque() throws Exception {
        // "precoUnitario" e "total" adulterados no corpo são ignorados.
        String resposta = criarPedido("ana@exemplo.com", """
                [{"sku": "VASO-TC", "quantidade": 2, "precoUnitario": 0.01}, {"sku": "PLACA-RS", "quantidade": 1}]""",
                ", \"total\": 0.01")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.total").value(139.7)) // 2 × 44,90 + 24,90 + 25,00 de frete
                .andExpect(jsonPath("$.pagarAte").isString())
                .andReturn().getResponse().getContentAsString();

        // Estoque reservado: as 2 peças prontas saíram do estoque.
        assertThat(estoqueDe(vaso)).isZero();

        // Prazo: produção 3 dias úteis (sob encomenda é o maior) + 7 de frete.
        String token = JsonPath.read(resposta, "$.token");
        LocalDate esperada = DiasUteis.somar(LocalDate.now(ZoneId.of("America/Sao_Paulo")), 10);
        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.prazoProducaoDias").value(3))
                .andExpect(jsonPath("$.fretePrazoDias").value(7))
                .andExpect(jsonPath("$.dataEstimadaEntrega").value(esperada.toString()))
                .andExpect(jsonPath("$.itens[0].precoUnitario").value(44.9))
                .andExpect(jsonPath("$.subtotal").value(114.7));
    }

    @Test
    void pedidoSemEstoqueSuficienteERecusadoSemReservarNada() throws Exception {
        // Plaquinha (sem reserva) vem primeiro; o vaso pede 3 mas só há 2.
        criarPedido("ana@exemplo.com", """
                [{"sku": "PLACA-RS", "quantidade": 1}, {"sku": "VASO-TC", "quantidade": 3}]""", "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("peças prontas suficientes")));

        assertThat(estoqueDe(vaso)).isEqualTo(2);
        mockMvc.perform(get("/api/admin/pedidos").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void doisClientesDisputandoAUltimaUnidadeSoUmLeva() throws Exception {
        long filamento = criarFilamento("PLA Preto", "100.00", "1000");
        long ultimo = criarProduto("Última peça", "30.00");
        long peca = adicionarPeca(ultimo, "Corpo", 1, 60, "20", "50", "50", "50");
        long variante = criarVariante(ultimo, "Preto", "ULTIMA-PT", peca, filamento);
        produzir(variante, 1);
        publicar(ultimo);

        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (String email : new String[]{"cliente1@exemplo.com", "cliente2@exemplo.com"}) {
            Callable<Integer> tarefa = () -> {
                largada.await();
                return criarPedido(email, "[{\"sku\": \"ULTIMA-PT\", \"quantidade\": 1}]", "")
                        .andReturn().getResponse().getStatus();
            };
            resultados.add(executor.submit(tarefa));
        }
        largada.countDown(); // os dois pedidos saem juntos
        List<Integer> status = new ArrayList<>();
        for (Future<Integer> resultado : resultados) {
            status.add(resultado.get());
        }
        executor.shutdown();

        assertThat(status).containsExactlyInAnyOrder(201, 409);
        assertThat(estoqueDe(ultimo)).isZero();
    }

    @Test
    void produtoEmRascunhoOuSkuInexistenteNaoEntraNoPedido() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"NAO-EXISTE\", \"quantidade\": 1}]", "")
                .andExpect(status().isConflict());
    }

    @Test
    void validaCamposDoCheckout() throws Exception {
        mockMvc.perform(post("/api/pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itens": [{"sku": "VASO-TC", "quantidade": 1}],
                                 "cliente": {"nome": "", "email": "x", "whatsapp": "1"},
                                 "endereco": {"cep": "123", "logradouro": "", "numero": "", "bairro": "", "cidade": "", "uf": "S"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['cliente.nome']").value("Informe seu nome."))
                .andExpect(jsonPath("$.campos['endereco.cep']").exists())
                .andExpect(jsonPath("$.campos['endereco.uf']").exists())
                .andExpect(jsonPath("$.campos.metodoPagamento").value("Escolha Pix ou cartão."));
    }

    // ---------- CEP ----------

    @Test
    void cepPreencheCidadeEEstadoPeloServidor() throws Exception {
        mockMvc.perform(get("/api/cep/01001-000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cidade").value("São Paulo"))
                .andExpect(jsonPath("$.uf").value("SP"));
        mockMvc.perform(get("/api/cep/99999999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/cep/" + ConfiguracaoDeTeste.CEP_FORA_DO_AR)).andExpect(status().isServiceUnavailable());

        // No pedido, cidade e estado oficiais substituem o que foi digitado.
        String token = token(criarPedido("ana@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", ""));
        mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(jsonPath("$.cidade").value("São Paulo"))
                .andExpect(jsonPath("$.uf").value("SP"));
    }

    @Test
    void cepInexistenteRecusaOPedidoMasServicoForaDoArNao() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "", "99999999")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['endereco.cep']", containsString("CEP não encontrado")));
        criarPedido("bia@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "", ConfiguracaoDeTeste.CEP_FORA_DO_AR)
                .andExpect(status().isCreated());
    }

    // ---------- Expiração ----------

    @Test
    void reservaExpiradaCancelaOPedidoEDevolveOEstoque() throws Exception {
        String token = token(criarPedido("ana@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]", ""));
        assertThat(estoqueDe(vaso)).isZero();

        // Ainda no prazo: nada acontece.
        assertThat(pedidoService.expirarVencidos()).isZero();

        jdbcTemplate.update("UPDATE pedidos SET pagar_ate = now() - interval '1 minute' WHERE token = ?", token);
        assertThat(pedidoService.expirarVencidos()).isEqualTo(1);

        assertThat(estoqueDe(vaso)).isEqualTo(2);
        mockMvc.perform(get("/api/admin/pedidos/1").with(ADMIN))
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.historico[-1].autor").value("sistema"))
                .andExpect(jsonPath("$.itens[0].estoqueReservado").value(0));
        // Rodar de novo não devolve o estoque duas vezes.
        assertThat(pedidoService.expirarVencidos()).isZero();
        assertThat(estoqueDe(vaso)).isEqualTo(2);
    }

    @Test
    void pedidoPagoNaoExpira() throws Exception {
        String token = token(criarPedido("ana@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}]", ""));
        mudarStatus(1, "PAGO").andExpect(status().isOk());
        jdbcTemplate.update("UPDATE pedidos SET pagar_ate = now() - interval '1 minute' WHERE token = ?", token);

        assertThat(pedidoService.expirarVencidos()).isZero();
        assertThat(estoqueDe(vaso)).isEqualTo(1);
    }

    // ---------- Transições ----------

    @Test
    void fluxoCompletoComTransicoesValidas() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}]", "").andExpect(status().isCreated());

        mudarStatus(1, "PAGO").andExpect(status().isOk()).andExpect(jsonPath("$.pagarAte").doesNotExist());
        mudarStatus(1, "PRONTO_PARA_ENVIO").andExpect(status().isOk()); // pronta entrega pula a produção
        mockMvc.perform(put("/api/admin/pedidos/1/rastreio").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\": \"BR123456789BR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoRastreio").value("BR123456789BR"));
        mudarStatus(1, "ENVIADO").andExpect(status().isOk());
        mudarStatus(1, "ENTREGUE").andExpect(status().isOk())
                .andExpect(jsonPath("$.proximosStatus", hasSize(0)))
                .andExpect(jsonPath("$.historico", hasSize(5)));

        // ENTREGUE é final; o estoque não volta.
        mudarStatus(1, "CANCELADO").andExpect(status().isConflict());
        assertThat(estoqueDe(vaso)).isEqualTo(1);
    }

    @Test
    void transicoesInvalidasSaoRecusadas() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}]", "").andExpect(status().isCreated());

        mudarStatus(1, "ENVIADO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("Não é possível passar de AGUARDANDO_PAGAMENTO para ENVIADO."));
        mudarStatus(1, "ENTREGUE").andExpect(status().isConflict());
        mockMvc.perform(get("/api/admin/pedidos/1").with(ADMIN))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.historico", hasSize(1)));
    }

    @Test
    void cancelarDevolveOEstoque() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]", "").andExpect(status().isCreated());
        mudarStatus(1, "PAGO").andExpect(status().isOk());

        mudarStatus(1, "CANCELADO").andExpect(status().isOk());

        assertThat(estoqueDe(vaso)).isEqualTo(2);
    }

    @Test
    void itemSobEncomendaEntraNaFilaQuandoPagoESaiSeCancelar() throws Exception {
        criarPedido("ana@exemplo.com", """
                [{"sku": "PLACA-RS", "quantidade": 3}, {"sku": "VASO-TC", "quantidade": 1}]""", "")
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/admin/fila").with(ADMIN)).andExpect(jsonPath("$.itens", hasSize(0)));

        mudarStatus(1, "PAGO").andExpect(status().isOk());

        // Só o item sob encomenda entra na fila (o vaso já está pronto).
        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].origem").value("PEDIDO"))
                .andExpect(jsonPath("$.itens[0].sku").value("PLACA-RS"))
                .andExpect(jsonPath("$.itens[0].quantidade").value(3))
                .andExpect(jsonPath("$.itens[0].pedidoId").value(1));

        mudarStatus(1, "CANCELADO").andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/fila").with(ADMIN)).andExpect(jsonPath("$.itens", hasSize(0)));
    }

    @Test
    void ajustarFreteRecalculaTotalSoAntesDoPagamento() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "").andExpect(status().isCreated());

        mockMvc.perform(put("/api/admin/pedidos/1/frete").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\": 12.50, \"prazoDias\": 4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(37.4)) // 24,90 + 12,50
                .andExpect(jsonPath("$.fretePrazoDias").value(4))
                .andExpect(jsonPath("$.frete.origem").value("MANUAL"))
                .andExpect(jsonPath("$.frete.servico").value("Correios PAC"));

        mudarStatus(1, "PAGO").andExpect(status().isOk());
        mockMvc.perform(put("/api/admin/pedidos/1/frete").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\": 1.00, \"prazoDias\": 1}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- Público e privacidade ----------

    @Test
    void rotaPublicaNaoMostraDadosInternosNemPessoais() throws Exception {
        String token = token(criarPedido("ana@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 1}]", ""));

        String publica = mockMvc.perform(get("/api/pedidos/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.itens[0].produto").value("Vaso canelado"))
                .andExpect(jsonPath("$.total").value(69.9))
                .andReturn().getResponse().getContentAsString();

        assertThat(publica).doesNotContain("ana@exemplo.com", "91234-5678", "Rua das Flores", "\"numero",
                "\"logradouro", "\"estoque", "Reservado", "\"autor", "\"custo", "\"sku", "\"token", "\"id\"");
    }

    @Test
    void tokenInexistenteResponde404() throws Exception {
        mockMvc.perform(get("/api/pedidos/{token}", "nao-existe-este-token-de-pedido-1234567890"))
                .andExpect(status().isNotFound());
    }

    @Test
    void resumoDoCheckoutMostraProdutosEPrazoDeProducao() throws Exception {
        // O frete depende do CEP: vem de /api/frete/cotar (ver FreteTest).
        mockMvc.perform(post("/api/checkout/resumo").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itens\": [{\"sku\": \"VASO-TC\", \"quantidade\": 1}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(44.9))
                .andExpect(jsonPath("$.prazoProducaoDias").value(1)) // preparo da pronta entrega
                .andExpect(jsonPath("$.freteGratisAcima").doesNotExist()) // frete grátis desligado
                .andExpect(jsonPath("$.podeFinalizar").value(true));
    }

    // ---------- Anti-abuso ----------

    @Test
    void limitaPedidosPorEmailECampoIscaNaoGrava() throws Exception {
        for (int i = 0; i < 3; i++) {
            criarPedido("mesmo@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "").andExpect(status().isCreated());
        }
        criarPedido("mesmo@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "")
                .andExpect(status().isTooManyRequests());

        criarPedido("robo@exemplo.com", "[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]", ", \"website\": \"http://spam\"")
                .andExpect(status().isCreated());
        assertThat(estoqueDe(vaso)).isEqualTo(2); // o robô não reservou nada
    }

    // ---------- Painel e funil ----------

    @Test
    void painelListaComFiltroEBuscaEExigeLogin() throws Exception {
        criarPedido("ana@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "").andExpect(status().isCreated());
        criarPedido("bia@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "").andExpect(status().isCreated());
        mudarStatus(1, "PAGO").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/pedidos").param("status", "PAGO").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(1));
        mockMvc.perform(get("/api/admin/pedidos").param("busca", "BIA@").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value(2));

        mockMvc.perform(get("/api/admin/pedidos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/funil")).andExpect(status().isUnauthorized());
    }

    @Test
    void funilContaEtapasSemDadosPessoais() throws Exception {
        for (int i = 0; i < 4; i++) {
            registrarFunil("PRODUTO_VISTO").andExpect(status().isNoContent());
        }
        registrarFunil("CARRINHO_ADICIONADO").andExpect(status().isNoContent());
        // Etapas do servidor não podem ser registradas pela vitrine.
        registrarFunil("PEDIDO_PAGO").andExpect(status().isBadRequest());
        registrarFunil("INVENTADA").andExpect(status().isBadRequest());

        criarPedido("ana@exemplo.com", "[{\"sku\": \"PLACA-RS\", \"quantidade\": 1}]", "").andExpect(status().isCreated());
        mudarStatus(1, "PAGO").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/funil").with(ADMIN))
                .andExpect(jsonPath("$.etapas[0].etapa").value("PRODUTO_VISTO"))
                .andExpect(jsonPath("$.etapas[0].quantidade").value(4))
                .andExpect(jsonPath("$.etapas[1].quantidade").value(1))
                .andExpect(jsonPath("$.etapas[1].percentual").value(25.0))
                .andExpect(jsonPath("$.etapas[3].etapa").value("PEDIDO_CRIADO"))
                .andExpect(jsonPath("$.etapas[3].quantidade").value(1))
                .andExpect(jsonPath("$.etapas[4].quantidade").value(1));

        // A tabela só tem dia, etapa e quantidade.
        assertThat(jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'funil_contagens'", String.class))
                .containsExactlyInAnyOrder("dia", "etapa", "quantidade");
    }

    // ---------- Apoio ----------

    private ResultActions criarPedido(String email, String itensJson, String extra) throws Exception {
        return criarPedido(email, itensJson, extra, ConfiguracaoDeTeste.CEP_SE);
    }

    private ResultActions criarPedido(String email, String itensJson, String extra, String cep) throws Exception {
        return mockMvc.perform(post("/api/pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"itens": %s,
                         "cliente": {"nome": "Ana Cliente", "email": "%s", "whatsapp": "(11) 91234-5678"},
                         "endereco": {"cep": "%s", "logradouro": "Rua das Flores", "numero": "100",
                                      "bairro": "Centro", "cidade": "Cidade Digitada", "uf": "RJ"},
                         "freteOpcao": "me-1", "metodoPagamento": "PIX"%s}
                        """.formatted(itensJson, email, cep, extra)));
    }

    private static String token(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    private ResultActions mudarStatus(long id, String status) throws Exception {
        return mockMvc.perform(post("/api/admin/pedidos/{id}/status", id).with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}"));
    }

    private ResultActions registrarFunil(String etapa) throws Exception {
        return mockMvc.perform(post("/api/funil").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"etapa\": \"" + etapa + "\"}"));
    }

    private int estoqueDe(long produtoId) throws Exception {
        String produto = mockMvc.perform(get("/api/admin/produtos/{id}", produtoId).with(ADMIN))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(produto, "$.variantes[0].estoque")).intValue();
    }
}
