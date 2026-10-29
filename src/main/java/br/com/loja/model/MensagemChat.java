package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Uma pergunta do cliente no chat e, quando chega, a resposta do agente. O status só muda pelos métodos
 * abaixo, que nunca tiram uma mensagem de RESPONDIDA ou FALHOU (consultas repetidas não desfazem nada).
 */
@Entity
@Table(name = "chat_mensagens")
public class MensagemChat {

    /** Tamanho máximo guardado da resposta (o agente responde em até 4 frases; a FAQ pode ser maior). */
    public static final int RESPOSTA_MAXIMA = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversa_id", nullable = false, updatable = false)
    private ConversaChat conversa;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String codigo;

    @Column(nullable = false, length = 2000, updatable = false)
    private String pergunta;

    @Column(length = RESPOSTA_MAXIMA)
    private String resposta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusMensagemChat status = StatusMensagemChat.ENVIANDO;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private OrigemRespostaChat origem;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private MotivoFalhaChat motivo;

    @Column(name = "agente_id", length = 64)
    private String agenteId;

    @Column(name = "tempo_ms")
    private Integer tempoMs;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "enviada_em")
    private Instant enviadaEm;

    @Column(name = "respondida_em")
    private Instant respondidaEm;

    /** Exigido pelo JPA. */
    protected MensagemChat() {
    }

    public MensagemChat(ConversaChat conversa, String codigo, String pergunta) {
        this.conversa = conversa;
        this.codigo = codigo;
        this.pergunta = pergunta;
        this.criadoEm = Instant.now();
    }

    /** O agente aceitou a pergunta e devolveu o ID dela. */
    public void aceitar(String agenteId) {
        if (status == StatusMensagemChat.ENVIANDO) {
            this.agenteId = agenteId;
            this.status = StatusMensagemChat.NA_FILA;
            // Na precisão do banco: a estimativa da fila compara este horário com o das outras perguntas.
            this.enviadaEm = Instant.now().truncatedTo(ChronoUnit.MICROS);
        }
    }

    /** Na fila ou processando, conforme o agente. */
    public void atualizarAndamento(StatusMensagemChat andamento) {
        if (status.isPendente()
                && (andamento == StatusMensagemChat.NA_FILA || andamento == StatusMensagemChat.PROCESSANDO)) {
            this.status = andamento;
        }
    }

    public void responder(String texto, OrigemRespostaChat origem, Integer tempoMs) {
        if (!status.isPendente()) {
            return;
        }
        this.resposta = texto.length() > RESPOSTA_MAXIMA ? texto.substring(0, RESPOSTA_MAXIMA) : texto;
        this.origem = origem;
        this.tempoMs = tempoMs == null || tempoMs < 0 ? null : tempoMs;
        this.status = StatusMensagemChat.RESPONDIDA;
        this.respondidaEm = Instant.now();
    }

    public void falhar(MotivoFalhaChat motivo) {
        if (status.isPendente()) {
            this.status = StatusMensagemChat.FALHOU;
            this.motivo = motivo;
            this.respondidaEm = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public ConversaChat getConversa() {
        return conversa;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getPergunta() {
        return pergunta;
    }

    public String getResposta() {
        return resposta;
    }

    public StatusMensagemChat getStatus() {
        return status;
    }

    public OrigemRespostaChat getOrigem() {
        return origem;
    }

    public MotivoFalhaChat getMotivo() {
        return motivo;
    }

    public String getAgenteId() {
        return agenteId;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getEnviadaEm() {
        return enviadaEm;
    }
}
