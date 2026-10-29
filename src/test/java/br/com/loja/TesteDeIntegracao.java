package br.com.loja;

import br.com.loja.frete.CacheDeCotacoes;
import br.com.loja.service.LimitadorPorIp;
import br.com.loja.service.TentativasDeLogin;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração: sobe a aplicação inteira contra o PostgreSQL do Testcontainers
 * e expõe o MockMvc para simular requisições HTTP. Todas as classes que herdam daqui usam
 * exatamente a mesma configuração, então o Spring reaproveita o contexto (e o contêiner).
 *
 * <p>Antes de cada teste, o banco volta ao estado inicial (sem produtos, filamentos ou fila, e
 * configurações padrão das migrações), para um teste não interferir no outro.
 *
 * <p>O Melhor Envio é o {@link MelhorEnvioSimulado}: um servidor HTTP local que volta à resposta
 * padrão (PAC R$ 25,00 em 7 dias; SEDEX R$ 41,90 em 3 dias) antes de cada teste. O Mercado Pago é o
 * {@link MercadoPagoSimulado}: cria páginas de pagamento e devolve os pagamentos que cada teste cadastrar.
 * O agente do chat é o {@link AgenteSimulado}, com o mesmo contrato HTTP do agente real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, ConfiguracaoDeTeste.class})
public abstract class TesteDeIntegracao {

    /** Simula um admin logado (o login em si é testado em AutenticacaoTest). */
    protected static final RequestPostProcessor ADMIN = user("admin@teste.local").roles("ADMIN");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    private LimitadorPorIp limitadorPorIp;

    @Autowired
    private CacheDeCotacoes cacheDeCotacoes;

    @Autowired
    private TentativasDeLogin tentativasDeLogin;

    /** Um só para a suíte inteira (o contexto do Spring também é um só). */
    protected static final MelhorEnvioSimulado MELHOR_ENVIO = MelhorEnvioSimulado.iniciar();
    protected static final MercadoPagoSimulado MERCADO_PAGO = MercadoPagoSimulado.iniciar();
    protected static final AgenteSimulado AGENTE = AgenteSimulado.iniciar();

    @DynamicPropertySource
    static void apontarParaOSimulador(DynamicPropertyRegistry registro) {
        registro.add("loja.frete.melhor-envio.url-sandbox", MELHOR_ENVIO::url);
        registro.add("loja.pagamentos.mercado-pago.url-api", MERCADO_PAGO::url);
        registro.add("loja.chat.agente.url", AGENTE::url);
    }

    @BeforeEach
    void limparBanco() {
        // CASCADE apaga também imagens, peças, variantes, componentes e tudo o que pertence às encomendas.
        jdbcTemplate.execute("TRUNCATE TABLE fila_producao, pedidos, encomendas, produtos, filamentos, funil_contagens, "
                + "chat_conversas RESTART IDENTITY CASCADE");
        jdbcTemplate.update("""
                UPDATE configuracoes SET potencia_media_w = 80.00, preco_kwh = 0.90, volume_largura_mm = 180.00,
                       volume_profundidade_mm = 180.00, volume_altura_mm = 180.00, valor_hora_maquina = 1.50,
                       valor_hora_mao_de_obra = 20.00, percentual_falhas = 10.00, percentual_imposto = 6.00,
                       margem_alvo = 30.00, percentual_sinal_padrao = 50.00, estoque_canais_sob_encomenda = 10,
                       preparo_pronta_entrega_dias = 1, expiracao_reserva_minutos = 30,
                       frete_gratis_ativo = false, frete_gratis_acima = 200.00, parcelas_maximas = 1,
                       empresa_razao_social = NULL, empresa_cnpj = NULL, empresa_email = NULL,
                       empresa_whatsapp = NULL, empresa_endereco = NULL
                 WHERE id = 1""");
        jdbcTemplate.execute("TRUNCATE TABLE solicitacoes_privacidade RESTART IDENTITY");
        jdbcTemplate.update("UPDATE frete_reserva SET valor = 25.00, prazo_dias = 7");
        // Canais como na migração V11 (o site herdou os 5% da antiga "% de taxa").
        jdbcTemplate.update("""
                UPDATE canais_venda SET
                       comissao_percentual = CASE canal WHEN 'SITE' THEN 5.00 WHEN 'MERCADO_LIVRE' THEN 14.00 ELSE 20.00 END,
                       taxa_fixa = CASE canal WHEN 'SITE' THEN 0 WHEN 'MERCADO_LIVRE' THEN 6.50 ELSE 4.00 END""");
        MELHOR_ENVIO.reiniciar();
        MERCADO_PAGO.reiniciar();
        AGENTE.reiniciar();
        cacheDeCotacoes.limpar();
        // O limite por IP fica em memória; zera para um teste não esbarrar no limite de outro.
        limitadorPorIp.limpar();
        tentativasDeLogin.limpar();
    }

    // ---------- Ajudantes para montar cenários pela API ----------

    protected long criarFilamento(String nome, String precoKg, String estoqueGramas) throws Exception {
        String json = """
                {"nome": "%s", "material": "PLA", "cor": "%s", "precoKg": %s, "estoqueGramas": %s}
                """.formatted(nome, nome, precoKg, estoqueGramas);
        return idDe(postAdmin("/api/admin/filamentos", json), "$.id");
    }

    protected long criarProduto(String nome, String preco) throws Exception {
        return idDe(postAdmin("/api/admin/produtos", produtoJson(nome, preco, "EM_ESTOQUE", null, null, 0, "0")), "$.id");
    }

    /** Todo produto de teste já vem com embalagem para o frete: 300 g, 20 × 15 × 10 cm. */
    protected static String produtoJson(String nome, String preco, String disponibilidade, Integer prazo,
                                        String observacoes, int montagemMin, String embalagem) {
        return """
                {
                  "nome": "%s",
                  "descricao": "Descrição de teste",
                  "precoVenda": %s,
                  "disponibilidade": "%s",
                  "prazoProducaoDias": %s,
                  "observacoesPreparo": %s,
                  "tempoMontagemMin": %d,
                  "custoEmbalagem": %s,
                  "pesoEmbaladoGramas": 300,
                  "embalagemComprimentoCm": 20,
                  "embalagemLarguraCm": 15,
                  "embalagemAlturaCm": 10
                }
                """.formatted(nome, preco, disponibilidade, prazo, observacoes == null ? "null" : "\"" + observacoes + "\"",
                montagemMin, embalagem);
    }

    /** Devolve o ID da peça criada (a última da lista, que é ordenada por ID). */
    protected long adicionarPeca(long produtoId, String nome, int quantidade, int minutos, String gramas,
                                 String largura, String profundidade, String altura) throws Exception {
        String json = """
                {"nome": "%s", "quantidade": %d, "tempoImpressaoMin": %d, "gramas": %s,
                 "larguraMm": %s, "profundidadeMm": %s, "alturaMm": %s}
                """.formatted(nome, quantidade, minutos, gramas, largura, profundidade, altura);
        return idDe(postAdmin("/api/admin/produtos/" + produtoId + "/pecas", json), "$.pecas[-1].id");
    }

    /** @param pecaEFilamento pares (ID da peça, ID do filamento) */
    protected long criarVariante(long produtoId, String nome, String sku, long... pecaEFilamento) throws Exception {
        return idDe(postAdmin("/api/admin/produtos/" + produtoId + "/variantes",
                varianteJson(nome, sku, pecaEFilamento)), "$.variantes[-1].id");
    }

    protected static String varianteJson(String nome, String sku, long... pecaEFilamento) {
        StringBuilder itens = new StringBuilder();
        for (int i = 0; i < pecaEFilamento.length; i += 2) {
            if (!itens.isEmpty()) {
                itens.append(", ");
            }
            itens.append("{\"pecaId\": ").append(pecaEFilamento[i])
                    .append(", \"filamentoId\": ").append(pecaEFilamento[i + 1]).append("}");
        }
        return """
                {"nome": "%s", "sku": "%s", "filamentos": [%s]}
                """.formatted(nome, sku, itens);
    }

    protected void publicar(long produtoId) throws Exception {
        mockMvc.perform(post("/api/admin/produtos/{id}/publicar", produtoId).with(ADMIN).with(csrf()))
                .andExpect(status().isOk());
    }

    protected void produzir(long varianteId, int quantidade) throws Exception {
        postAdmin("/api/admin/producao", """
                {"varianteId": %d, "quantidade": %d}
                """.formatted(varianteId, quantidade));
    }

    /** POST como admin, exigindo 2xx; devolve o corpo da resposta. */
    protected String postAdmin(String url, String json) throws Exception {
        return mockMvc.perform(post(url).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
    }

    protected static long idDe(String json, String caminho) {
        return ((Number) JsonPath.read(json, caminho)).longValue();
    }
}
