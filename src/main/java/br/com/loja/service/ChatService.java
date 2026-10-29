package br.com.loja.service;

import br.com.loja.chat.AgenteAtendimento;
import br.com.loja.chat.AgenteAtendimento.Resultado;
import br.com.loja.chat.AgenteAtendimento.TrocaAnterior;
import br.com.loja.chat.AgenteIndisponivelException;
import br.com.loja.config.ChatProperties;
import br.com.loja.dto.ChatConversaResposta;
import br.com.loja.dto.ChatMensagemResposta;
import br.com.loja.dto.ChatRequisicao;
import br.com.loja.model.ConversaChat;
import br.com.loja.model.MensagemChat;
import br.com.loja.model.MotivoFalhaChat;
import br.com.loja.model.OrigemRespostaChat;
import br.com.loja.model.StatusMensagemChat;
import br.com.loja.repository.ConversaChatRepository;
import br.com.loja.repository.MensagemChatRepository;
import br.com.loja.service.excecao.AtendimentoIndisponivelException;
import br.com.loja.service.excecao.LimiteExcedidoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Chat de atendimento da vitrine. O navegador fala só com a loja; a loja guarda a pergunta, confere os
 * limites, repassa ao agente com a chave (que o navegador nunca vê) e consulta o resultado quando o
 * navegador pergunta (a cada ~2 s).
 * <ul>
 *   <li>o histórico fica no banco, e as últimas trocas vão junto para o agente, porque o modelo não lembra;</li>
 *   <li>as chamadas ao agente ficam FORA das transações, para não segurar linhas travadas durante a rede;</li>
 *   <li>os logs levam só IDs, status e motivos, nunca o texto (que pode ter e-mail, telefone ou CPF).</li>
 * </ul>
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final int MENSAGENS_DA_CONVERSA = 20;
    /** O agente aceita até 2000 caracteres em cada pergunta e resposta do histórico. */
    private static final int TAMANHO_MAXIMO_HISTORICO = 2000;
    private static final String PREFIXO_LIMITE_IP = "chat:";

    private final SecureRandom aleatorio = new SecureRandom();

    private final AgenteAtendimento agente;
    private final ConversaChatRepository conversas;
    private final MensagemChatRepository mensagens;
    private final LimitadorPorIp limitadorPorIp;
    private final ChatProperties propriedades;
    private final TransactionTemplate transacao;

    public ChatService(AgenteAtendimento agente, ConversaChatRepository conversas, MensagemChatRepository mensagens,
                       LimitadorPorIp limitadorPorIp, ChatProperties propriedades, PlatformTransactionManager gerenciador) {
        this.agente = agente;
        this.conversas = conversas;
        this.mensagens = mensagens;
        this.limitadorPorIp = limitadorPorIp;
        this.propriedades = propriedades;
        this.transacao = new TransactionTemplate(gerenciador);
    }

    // ===================== Perguntar =====================

    /**
     * Guarda a pergunta e a repassa ao agente. Respostas da FAQ já saem prontas no agente, então uma
     * consulta logo em seguida devolve a resposta sem esperar a primeira volta do navegador.
     *
     * @throws LimiteExcedidoException          acima do limite da conversa ou do IP (nada é gravado)
     * @throws AtendimentoIndisponivelException o agente não aceitou (a pergunta fica gravada como FALHOU)
     */
    public ChatMensagemResposta perguntar(ChatRequisicao r, String ip) {
        if (!limitadorPorIp.permitido(PREFIXO_LIMITE_IP + ip, propriedades.limitePorIpHora())) {
            throw new LimiteExcedidoException("Muitas perguntas enviadas desta conexão. Espere um pouco e tente de novo.");
        }
        String texto = r.texto().trim();
        Envio envio = transacao.execute(s -> registrar(r.conversa(), texto));
        // Conta toda pergunta gravada, mesmo se o agente recusar: tentativas seguidas também pesam no agente.
        limitadorPorIp.registrar(PREFIXO_LIMITE_IP + ip);

        try {
            String agenteId = agente.enviar(texto, envio.usuarioId(), envio.historico());
            aplicar(envio.mensagemId(), m -> m.aceitar(agenteId));
        } catch (AgenteIndisponivelException e) {
            aplicar(envio.mensagemId(), m -> m.falhar(e.getMotivo()));
            log.warn("Chat: pergunta {} não foi aceita pelo agente ({}).", envio.mensagemId(), e.getMotivo());
            throw new AtendimentoIndisponivelException(aviso(e.getMotivo()), e.getMotivo(), envio.conversa(), envio.codigo());
        }
        MensagemChat mensagem = atualizarPendente(buscarPorCodigo(envio.codigo()));
        return mapear(mensagem, envio.conversa());
    }

    private Envio registrar(String tokenConversa, String texto) {
        ConversaChat conversa = tokenConversa == null || tokenConversa.isBlank() ? null
                : conversas.findByToken(tokenConversa.trim()).orElse(null);
        if (conversa == null) {
            // Sem token, ou token de uma conversa já apagada: começa outra.
            conversa = conversas.save(new ConversaChat(gerarToken()));
        } else {
            Instant umaHora = Instant.now().minus(Duration.ofHours(1));
            long recentes = mensagens.countByConversaIdAndCriadoEmAfterAndStatusNot(conversa.getId(), umaHora,
                    StatusMensagemChat.FALHOU);
            if (recentes >= propriedades.limitePorConversaHora()) {
                throw new LimiteExcedidoException("Você enviou muitas perguntas em pouco tempo. "
                        + "Espere um pouco e tente de novo.");
            }
        }
        conversa.registrarAtividade();
        List<TrocaAnterior> historico = historico(conversa);
        MensagemChat mensagem = mensagens.save(new MensagemChat(conversa, gerarToken(), texto));
        return new Envio(mensagem.getId(), mensagem.getCodigo(), conversa.getToken(), usuarioDoAgente(conversa), historico);
    }

    /** As últimas trocas, da mais antiga para a mais recente, cortadas no tamanho que o agente aceita. */
    private List<TrocaAnterior> historico(ConversaChat conversa) {
        if (propriedades.historicoEnviado() <= 0) {
            return List.of();
        }
        List<TrocaAnterior> trocas = new ArrayList<>();
        for (MensagemChat m : mensagens.ultimasRespondidas(conversa.getId(), Limit.of(propriedades.historicoEnviado()))) {
            trocas.add(new TrocaAnterior(cortar(m.getPergunta()), cortar(m.getResposta())));
        }
        Collections.reverse(trocas);
        return trocas;
    }

    /**
     * O agente conta o limite diário do Claude por usuario_id (e guarda só um hash dele). A conversa é o
     * "usuário" do chat; o token não vai, porque é o que dá acesso ao histórico.
     */
    private static String usuarioDoAgente(ConversaChat conversa) {
        return "site-" + conversa.getId();
    }

    // ===================== Consultar =====================

    /** Situação da pergunta; se ainda está pendente, consulta o agente antes de responder. */
    public ChatMensagemResposta consultar(String codigo) {
        return mapear(atualizarPendente(buscarPorCodigo(codigo)), null);
    }

    /** Últimas mensagens da conversa, para a janela de chat reabrir em outra página. Não consulta o agente. */
    @Transactional(readOnly = true)
    public ChatConversaResposta buscarConversa(String token) {
        ConversaChat conversa = conversas.findByToken(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conversa não encontrada."));
        List<ChatMensagemResposta> lista = new ArrayList<>();
        for (MensagemChat m : mensagens.findByConversaIdOrderByIdDesc(conversa.getId(), Limit.of(MENSAGENS_DA_CONVERSA))) {
            lista.add(mapear(m, null));
        }
        Collections.reverse(lista);
        return new ChatConversaResposta(conversa.getToken(), lista);
    }

    private MensagemChat atualizarPendente(MensagemChat m) {
        if (!m.getStatus().isPendente()) {
            return m;
        }
        Instant expirou = Instant.now().minus(propriedades.agente().expiracao());
        if (m.getAgenteId() == null) {
            // Ainda a caminho do agente (ou o servidor caiu no meio do envio).
            return m.getCriadoEm().isBefore(expirou) ? aplicar(m.getId(), x -> x.falhar(MotivoFalhaChat.SEM_RESULTADO)) : m;
        }
        if (m.getEnviadaEm().isBefore(expirou)) {
            // O agente já apagou o resultado: nem adianta perguntar.
            return aplicar(m.getId(), x -> x.falhar(MotivoFalhaChat.SEM_RESULTADO));
        }
        Resultado resultado;
        try {
            resultado = agente.consultar(m.getAgenteId()).orElse(null);
        } catch (AgenteIndisponivelException e) {
            return m; // continua pendente: o navegador consulta de novo daqui a pouco
        }
        if (resultado == null) {
            log.warn("Chat: o agente não conhece mais a pergunta {} (reiniciou ou expirou).", m.getId());
            return aplicar(m.getId(), x -> x.falhar(MotivoFalhaChat.SEM_RESULTADO));
        }
        return aplicar(m.getId(), x -> aplicarResultado(x, resultado));
    }

    private static void aplicarResultado(MensagemChat m, Resultado r) {
        switch (r.status()) {
            case "na_fila" -> m.atualizarAndamento(StatusMensagemChat.NA_FILA);
            case "processando" -> m.atualizarAndamento(StatusMensagemChat.PROCESSANDO);
            case "concluido" -> {
                if (r.resposta() == null || r.resposta().isBlank()) {
                    log.error("Chat: o agente concluiu a pergunta {} sem resposta.", m.getId());
                    m.falhar(MotivoFalhaChat.ERRO_NO_AGENTE);
                } else {
                    m.responder(r.resposta().strip(), origem(r.origem()), r.tempoMs());
                }
            }
            case "erro" -> {
                log.warn("Chat: o agente falhou ao processar a pergunta {}.", m.getId());
                m.falhar(MotivoFalhaChat.ERRO_NO_AGENTE);
            }
            default -> log.warn("Chat: status desconhecido do agente para a pergunta {}.", m.getId());
        }
    }

    private static OrigemRespostaChat origem(String origem) {
        return switch (origem == null ? "" : origem) {
            case "faq" -> OrigemRespostaChat.FAQ;
            case "claude" -> OrigemRespostaChat.CLAUDE;
            case "indisponivel" -> OrigemRespostaChat.INDISPONIVEL;
            default -> null;
        };
    }

    // ===================== Limpeza =====================

    /** Apaga as conversas sem pergunta nova há mais que a retenção configurada (padrão 90 dias). */
    @Transactional
    public int apagarConversasAntigas() {
        return conversas.apagarInativasDesde(Instant.now().minus(propriedades.retencao()));
    }

    // ===================== Apoio =====================

    private ChatMensagemResposta mapear(MensagemChat m, String tokenConversa) {
        Integer aFrente = m.getStatus() == StatusMensagemChat.NA_FILA && m.getEnviadaEm() != null ? naFrente(m) : null;
        String aviso = m.getMotivo() == null ? null : aviso(m.getMotivo());
        return new ChatMensagemResposta(m.getCodigo(), tokenConversa, m.getPergunta(), m.getStatus(), m.getResposta(),
                m.getOrigem(), aFrente, aviso, m.getCriadoEm());
    }

    /** Estimativa (ver {@link MensagemChatRepository#contarNaFrente}); nunca passa do tamanho da fila do agente. */
    private int naFrente(MensagemChat m) {
        long contadas = mensagens.contarNaFrente(m.getEnviadaEm(), Instant.now().minus(propriedades.agente().expiracao()));
        return (int) Math.min(contadas, propriedades.agente().tamanhoFila());
    }

    /** Textos para o cliente quando não houve resposta. */
    static String aviso(MotivoFalhaChat motivo) {
        return switch (motivo) {
            case FILA_CHEIA -> "O atendimento está recebendo muitas perguntas agora. Tente de novo em alguns segundos.";
            case AGENTE_FORA_DO_AR -> "Nosso atendimento automático está fora do ar no momento. Tente de novo em "
                    + "alguns minutos ou fale conosco pelo WhatsApp.";
            case ERRO_NO_AGENTE -> "Não conseguimos responder a esta pergunta. Tente enviar de novo.";
            case SEM_RESULTADO -> "A resposta desta pergunta se perdeu. Tente enviar de novo.";
        };
    }

    private MensagemChat buscarPorCodigo(String codigo) {
        return mensagens.findByCodigo(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Mensagem não encontrada."));
    }

    /** Trava a mensagem, aplica a mudança (que nunca desfaz RESPONDIDA ou FALHOU) e devolve como ficou. */
    private MensagemChat aplicar(Long id, Consumer<MensagemChat> mudanca) {
        return transacao.execute(s -> {
            MensagemChat m = mensagens.buscarComTrava(id)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Mensagem não encontrada."));
            mudanca.accept(m);
            return m;
        });
    }

    private static String cortar(String texto) {
        return texto.length() > TAMANHO_MAXIMO_HISTORICO ? texto.substring(0, TAMANHO_MAXIMO_HISTORICO) : texto;
    }

    /** 32 bytes aleatórios (256 bits) em Base64 de URL: 43 caracteres, impossível de adivinhar. */
    private String gerarToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private record Envio(Long mensagemId, String codigo, String conversa, String usuarioId, List<TrocaAnterior> historico) {
    }
}
