package br.com.loja.controller;

import br.com.loja.AgenteSimulado;
import br.com.loja.TesteDeIntegracao;
import br.com.loja.service.ChatService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Chat de atendimento com o agente simulado: sucesso (FAQ na hora e Claude pela fila), histórico reenviado,
 * posição estimada na fila, fila cheia, agente fora do ar, chave recusada, resposta atrasada, pergunta
 * perdida ou com erro, limites por conversa e por IP, validação, logs sem dados pessoais e limpeza.
 */
class ChatTest extends TesteDeIntegracao {

    @Autowired
    private ChatService chatService;

    // ---------- Sucesso ----------

    @Test
    void respostaDaFaqJaVoltaNoEnvioEAChaveVaiSoParaOAgente() throws Exception {
        AGENTE.responderNaHora("Enviamos para todo o Brasil pelos Correios.", "faq");

        String corpo = perguntar(null, "Vocês entregam em Recife?")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RESPONDIDA"))
                .andExpect(jsonPath("$.resposta").value("Enviamos para todo o Brasil pelos Correios."))
                .andExpect(jsonPath("$.origem").value("FAQ"))
                .andExpect(jsonPath("$.pergunta").value("Vocês entregam em Recife?"))
                .andExpect(jsonPath("$.conversa").isString())
                .andExpect(jsonPath("$.id").isString())
                // Nada interno do agente vai para o navegador.
                .andExpect(jsonPath("$.agenteId").doesNotExist())
                .andExpect(jsonPath("$.tempoMs").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(corpo).doesNotContain("ag-1").doesNotContain(AgenteSimulado.CHAVE);

        AgenteSimulado.Requisicao enviada = AGENTE.recebidas("POST").getFirst();
        assertThat(enviada.caminho()).isEqualTo("/perguntas");
        assertThat(enviada.chave()).isEqualTo(AgenteSimulado.CHAVE);
        assertThat((String) JsonPath.read(enviada.corpo(), "$.texto")).isEqualTo("Vocês entregam em Recife?");
        assertThat((String) JsonPath.read(enviada.corpo(), "$.usuario_id")).isEqualTo("site-1");
        assertThat((List<?>) JsonPath.read(enviada.corpo(), "$.historico")).isEmpty();

        // A pergunta e a resposta ficam guardadas.
        Map<String, Object> linha = jdbcTemplate.queryForMap("SELECT pergunta, resposta, status, origem, agente_id FROM chat_mensagens");
        assertThat(linha).containsEntry("status", "RESPONDIDA").containsEntry("origem", "FAQ")
                .containsEntry("agente_id", "ag-1").containsEntry("pergunta", "Vocês entregam em Recife?");
    }

    @Test
    void perguntaDoClaudePassaPelaFilaAteAResposta() throws Exception {
        String id = idDe(perguntar(null, "Vocês fazem peça em PETG?")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("NA_FILA"))
                .andExpect(jsonPath("$.aFrente").value(0)));

        AGENTE.processando("ag-1");
        consultar(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSANDO"))
                .andExpect(jsonPath("$.aFrente").doesNotExist());

        AGENTE.concluir("ag-1", "Hoje trabalhamos só com PLA.", "claude");
        consultar(id).andExpect(jsonPath("$.status").value("RESPONDIDA"))
                .andExpect(jsonPath("$.resposta").value("Hoje trabalhamos só com PLA."))
                .andExpect(jsonPath("$.origem").value("CLAUDE"));

        // Já respondida: a consulta seguinte sai do banco, sem chamar o agente.
        int consultasAoAgente = AGENTE.recebidas("GET").size();
        consultar(id).andExpect(jsonPath("$.status").value("RESPONDIDA"));
        assertThat(AGENTE.recebidas("GET")).hasSize(consultasAoAgente);
    }

    @Test
    void reenviaAsUltimasTrocasValidasDaConversa() throws Exception {
        AGENTE.responderNaHora("Resposta 1.", "faq");
        String conversa = conversaDe(perguntar(null, "Pergunta 1?"));
        AGENTE.responderNaHora("Resposta 2.", "claude");
        perguntar(conversa, "Pergunta 2?");
        AGENTE.responderNaHora("Resposta 3.", "faq");
        perguntar(conversa, "Pergunta 3?");
        // A mensagem fixa de indisponível não serve de contexto para o modelo.
        AGENTE.responderNaHora("No momento não consigo responder.", "indisponivel");
        perguntar(conversa, "Pergunta 4?");

        perguntar(conversa, "Pergunta 5?").andExpect(status().isAccepted());

        String corpo = AGENTE.recebidas("POST").getLast().corpo();
        assertThat((String) JsonPath.read(corpo, "$.usuario_id")).isEqualTo("site-1");
        assertThat((List<?>) JsonPath.read(corpo, "$.historico")).hasSize(2);
        assertThat((String) JsonPath.read(corpo, "$.historico[0].pergunta")).isEqualTo("Pergunta 2?");
        assertThat((String) JsonPath.read(corpo, "$.historico[0].resposta")).isEqualTo("Resposta 2.");
        assertThat((String) JsonPath.read(corpo, "$.historico[1].pergunta")).isEqualTo("Pergunta 3?");
        assertThat((String) JsonPath.read(corpo, "$.historico[1].resposta")).isEqualTo("Resposta 3.");
    }

    @Test
    void conversaReabreComAsMensagensEmOrdem() throws Exception {
        AGENTE.responderNaHora("Sim, por encomenda.", "faq");
        String conversa = conversaDe(perguntar(null, "Fazem chaveiro com nome?"));
        AGENTE.responderNaHora("Em até 5 dias úteis.", "faq");
        perguntar(conversa, "Qual o prazo?");

        mockMvc.perform(get("/api/chat/conversas/{token}", conversa))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversa").value(conversa))
                .andExpect(jsonPath("$.mensagens", hasSize(2)))
                .andExpect(jsonPath("$.mensagens[0].pergunta").value("Fazem chaveiro com nome?"))
                .andExpect(jsonPath("$.mensagens[1].resposta").value("Em até 5 dias úteis."));

        mockMvc.perform(get("/api/chat/conversas/{token}", "nao-existe")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/chat/{id}", "nao-existe")).andExpect(status().isNotFound());
    }

    @Test
    void conversaDesconhecidaAbreOutra() throws Exception {
        AGENTE.responderNaHora("Olá!", "faq");
        String conversa = conversaDe(perguntar("token-de-uma-conversa-apagada", "Oi"));
        assertThat(conversa).isNotEqualTo("token-de-uma-conversa-apagada");
    }

    // ---------- Posição na fila ----------

    @Test
    void estimaQuantasPerguntasEstaoNaFrente() throws Exception {
        String primeira = idDe(perguntar(null, "Primeira?"));
        idDe(perguntar(null, "Segunda?"));
        String terceira = idDe(perguntar(null, "Terceira?").andExpect(jsonPath("$.aFrente").value(2)));

        // A primeira começou: continua na frente, junto com a segunda.
        AGENTE.processando("ag-1");
        consultar(primeira).andExpect(jsonPath("$.status").value("PROCESSANDO"));
        consultar(terceira).andExpect(jsonPath("$.aFrente").value(2));

        // A primeira terminou: só a segunda está na frente.
        AGENTE.concluir("ag-1", "Resposta.", "claude");
        consultar(primeira).andExpect(jsonPath("$.status").value("RESPONDIDA"));
        consultar(terceira).andExpect(jsonPath("$.status").value("NA_FILA")).andExpect(jsonPath("$.aFrente").value(1));

        // A terceira começou: a segunda acabou, mesmo que ninguém a tenha consultado.
        AGENTE.processando("ag-3");
        consultar(terceira).andExpect(jsonPath("$.status").value("PROCESSANDO"));
    }

    @Test
    void perguntaAbandonadaSaiDaContaQuandoUmaPosteriorComeca() throws Exception {
        idDe(perguntar(null, "Primeira, abandonada?"));
        String segunda = idDe(perguntar(null, "Segunda?"));
        String terceira = idDe(perguntar(null, "Terceira?"));

        // Ninguém mais consulta a primeira (já respondida no agente); a segunda começou e foi consultada.
        AGENTE.concluir("ag-1", "Resposta.", "claude");
        AGENTE.processando("ag-2");
        consultar(segunda).andExpect(jsonPath("$.status").value("PROCESSANDO"));

        consultar(terceira).andExpect(jsonPath("$.aFrente").value(1));
    }

    // ---------- Fila cheia, fora do ar, chave ----------

    @Test
    void filaCheiaGuardaAPerguntaEDevolveMensagemAmigavel() throws Exception {
        AGENTE.recusarEnvio(429, "{\"detail\": \"fila cheia, tente novamente em instantes\"}");

        perguntar(null, "Tem pronta entrega?")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.motivo").value("FILA_CHEIA"))
                .andExpect(jsonPath("$.erro").value(containsString("muitas perguntas agora")))
                // A conversa criada volta, para a próxima tentativa continuar nela.
                .andExpect(jsonPath("$.conversa").isString())
                .andExpect(jsonPath("$.id").isString());

        Map<String, Object> linha = jdbcTemplate.queryForMap("SELECT pergunta, status, motivo FROM chat_mensagens");
        assertThat(linha).containsEntry("pergunta", "Tem pronta entrega?").containsEntry("status", "FALHOU")
                .containsEntry("motivo", "FILA_CHEIA");
    }

    @Test
    void agenteForaDoArNoEnvio() throws Exception {
        AGENTE.foraDoAr(502);

        perguntar(null, "Qual o horário de atendimento?")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.motivo").value("AGENTE_FORA_DO_AR"))
                .andExpect(jsonPath("$.erro").value(containsString("fora do ar")));

        assertThat(jdbcTemplate.queryForObject("SELECT motivo FROM chat_mensagens", String.class))
                .isEqualTo("AGENTE_FORA_DO_AR");
    }

    @Test
    void agenteForaDoArDuranteAEsperaMantemAPerguntaNaFila() throws Exception {
        String id = idDe(perguntar(null, "Vocês aceitam Pix?"));

        AGENTE.foraDoAr(502);
        consultar(id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("NA_FILA"));

        AGENTE.foraDoAr(0);
        AGENTE.concluir("ag-1", "Aceitamos Pix e cartão.", "faq");
        consultar(id).andExpect(jsonPath("$.status").value("RESPONDIDA"));
    }

    @Test
    void chaveRecusadaPeloAgenteViraIndisponivel() throws Exception {
        AGENTE.aceitarChave("outra-chave");

        perguntar(null, "Oi").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.motivo").value("AGENTE_FORA_DO_AR"));
    }

    // ---------- Resposta atrasada, perdida ou com erro ----------

    @Test
    void agenteQueDemoraParaResponderNoEnvioPassaDoTempoLimite() throws Exception {
        // Uma pergunta normal antes: a primeira requisição da suíte demora mais (aquecimento) e falsearia a medida.
        perguntar(null, "Aquecendo?").andExpect(status().isAccepted());
        AGENTE.demorar(Duration.ofSeconds(3)); // tempo de resposta dos testes: 1 s

        long inicio = System.nanoTime();
        perguntar(null, "Oi, tudo bem?")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.motivo").value("AGENTE_FORA_DO_AR"));
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofMillis(2500));
    }

    @Test
    void consultaLentaNaoTravaENaoPerdeAPergunta() throws Exception {
        String id = idDe(perguntar(null, "Quanto custa o frete?"));

        AGENTE.demorar(Duration.ofSeconds(3));
        consultar(id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("NA_FILA"));

        AGENTE.demorar(Duration.ZERO);
        AGENTE.concluir("ag-1", "O frete aparece no fechamento do pedido.", "faq");
        consultar(id).andExpect(jsonPath("$.status").value("RESPONDIDA"));
    }

    @Test
    void semRespostaDepoisDaValidadeDoAgenteDesisteSemConsultar() throws Exception {
        String id = idDe(perguntar(null, "Ainda está aí?"));
        jdbcTemplate.update("UPDATE chat_mensagens SET enviada_em = enviada_em - INTERVAL '31 minutes'");
        int consultasAoAgente = AGENTE.recebidas("GET").size();

        consultar(id).andExpect(jsonPath("$.status").value("FALHOU"))
                .andExpect(jsonPath("$.aviso").value(containsString("se perdeu")));
        assertThat(AGENTE.recebidas("GET")).hasSize(consultasAoAgente);
    }

    @Test
    void perguntaEsquecidaPeloAgenteOuComErro() throws Exception {
        String esquecida = idDe(perguntar(null, "Primeira?"));
        String comErro = idDe(perguntar(null, "Segunda?"));

        AGENTE.esquecer("ag-1");
        consultar(esquecida).andExpect(jsonPath("$.status").value("FALHOU"))
                .andExpect(jsonPath("$.aviso").value(containsString("se perdeu")));

        AGENTE.falhar("ag-2");
        consultar(comErro).andExpect(jsonPath("$.status").value("FALHOU"))
                .andExpect(jsonPath("$.aviso").value(containsString("Não conseguimos responder")));

        assertThat(jdbcTemplate.queryForList("SELECT motivo FROM chat_mensagens ORDER BY id", String.class))
                .containsExactly("SEM_RESULTADO", "ERRO_NO_AGENTE");
    }

    // ---------- Limites ----------

    @Test
    void limitePorConversaNaoChegaAoAgente() throws Exception {
        AGENTE.responderNaHora("Resposta.", "faq");
        String conversa = conversaDe(perguntar(null, "Pergunta 1?"));
        // Mais 19 perguntas nesta hora: chega a 20, o limite.
        jdbcTemplate.update("""
                INSERT INTO chat_mensagens (conversa_id, codigo, pergunta, status, resposta, origem)
                SELECT 1, 'codigo-' || n, 'Pergunta antiga?', 'RESPONDIDA', 'Resposta.', 'FAQ'
                  FROM generate_series(2, 20) AS n""");
        int enviadas = AGENTE.recebidas("POST").size();

        perguntar(conversa, "Pergunta 21?")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.erro").value(containsString("muitas perguntas em pouco tempo")));
        assertThat(AGENTE.recebidas("POST")).hasSize(enviadas);

        // Perguntas que o agente não aceitou não contam.
        jdbcTemplate.update("UPDATE chat_mensagens SET status = 'FALHOU', motivo = 'FILA_CHEIA', resposta = NULL, "
                + "origem = NULL WHERE codigo = 'codigo-20'");
        perguntar(conversa, "Pergunta 21?").andExpect(status().isAccepted());
    }

    @Test
    void limitePorIp() throws Exception {
        AGENTE.responderNaHora("Resposta.", "faq");
        for (int i = 0; i < 30; i++) {
            perguntarDoIp("10.0.0.7", "Pergunta " + i + "?").andExpect(status().isAccepted());
        }

        perguntarDoIp("10.0.0.7", "Mais uma?")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.erro").value(containsString("desta conexão")));
        perguntarDoIp("10.0.0.8", "De outra conexão?").andExpect(status().isAccepted());
        assertThat(AGENTE.recebidas("POST")).hasSize(31);
    }

    // ---------- Validação e segurança ----------

    @Test
    void perguntaVaziaOuLongaDemaisNemChegaAoAgente() throws Exception {
        perguntar(null, "   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.texto").value("Escreva a sua pergunta."));
        perguntar(null, "a".repeat(2001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.texto").exists());
        mockMvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("{\"texto\": \"oi\"}"))
                .andExpect(status().isForbidden()); // sem CSRF

        assertThat(AGENTE.recebidas()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM chat_mensagens", Long.class)).isZero();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void logsNaoTrazemEmailTelefoneNemCpf(CapturedOutput saida) throws Exception {
        String texto = "Sou maria.silva@exemplo.com, telefone (11) 91234-5678, CPF 123.456.789-09";
        // O 422 do FastAPI repete a entrada recebida no corpo do erro.
        AGENTE.recusarEnvio(422, "{\"detail\": [{\"type\": \"value_error\", \"input\": \"" + texto + "\"}]}");
        perguntar(null, texto).andExpect(status().isServiceUnavailable());

        AGENTE.reiniciar();
        String id = idDe(perguntar(null, texto));
        AGENTE.falhar("ag-1");
        consultar(id).andExpect(jsonPath("$.status").value("FALHOU"));

        assertThat(saida.getAll()).contains("Chat:")
                .doesNotContain("maria.silva@exemplo.com")
                .doesNotContain("91234-5678")
                .doesNotContain("123.456.789-09");
    }

    // ---------- Limpeza ----------

    @Test
    void apagaConversasParadasHaMaisDe90Dias() throws Exception {
        AGENTE.responderNaHora("Resposta.", "faq");
        conversaDe(perguntar(null, "Antiga?"));
        String recente = conversaDe(perguntar(null, "Recente?"));
        jdbcTemplate.update("UPDATE chat_conversas SET atualizado_em = now() - INTERVAL '91 days' WHERE id = 1");

        assertThat(chatService.apagarConversasAntigas()).isEqualTo(1);

        assertThat(jdbcTemplate.queryForList("SELECT pergunta FROM chat_mensagens", String.class)).containsExactly("Recente?");
        mockMvc.perform(get("/api/chat/conversas/{token}", recente)).andExpect(status().isOk());
    }

    // ---------- Ajudantes ----------

    private ResultActions perguntar(String conversa, String texto) throws Exception {
        return perguntarDoIp("127.0.0.1", conversa, texto);
    }

    private ResultActions perguntarDoIp(String ip, String texto) throws Exception {
        return perguntarDoIp(ip, null, texto);
    }

    private ResultActions perguntarDoIp(String ip, String conversa, String texto) throws Exception {
        String corpo = conversa == null ? "{\"texto\": %s}".formatted(json(texto))
                : "{\"conversa\": %s, \"texto\": %s}".formatted(json(conversa), json(texto));
        return mockMvc.perform(post("/api/chat").with(csrf()).with(r -> {
            r.setRemoteAddr(ip);
            return r;
        }).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions consultar(String id) throws Exception {
        return mockMvc.perform(get("/api/chat/{id}", id));
    }

    private static String idDe(ResultActions resposta) throws Exception {
        return JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String conversaDe(ResultActions resposta) throws Exception {
        return JsonPath.read(resposta.andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString(),
                "$.conversa");
    }

    private static String json(String texto) {
        return "\"" + texto.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
