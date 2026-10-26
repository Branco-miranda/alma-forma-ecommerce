package br.com.loja.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Encomenda personalizada: pedido fora do catálogo ou com personalização que muda o preço.
 * O status só muda por {@link #mudarStatus}, que valida a transição e grava o histórico.
 */
@Entity
@Table(name = "encomendas")
public class Encomenda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusEncomenda status = StatusEncomenda.SOLICITADA;

    @Column(name = "cliente_nome", nullable = false, length = 120)
    private String clienteNome;

    @Column(name = "cliente_email", nullable = false, length = 254)
    private String clienteEmail;

    @Column(name = "cliente_whatsapp", nullable = false, length = 30)
    private String clienteWhatsapp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "produto_base_id")
    private Produto produtoBase;

    @Column(nullable = false, columnDefinition = "text")
    private String descricao;

    @Column(length = 500)
    private String personalizacao;

    @Column(name = "cor_desejada", length = 120)
    private String corDesejada;

    @Column(name = "medidas_aproximadas", length = 200)
    private String medidasAproximadas;

    @Embedded
    private Orcamento orcamento;

    @Embedded
    private EstimativaCusto estimativa;

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<FilamentoEstimado> filamentosEstimados = new ArrayList<>();

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ImagemEncomenda> imagens = new ArrayList<>();

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("criadoEm ASC, id ASC")
    private List<HistoricoEncomenda> historico = new ArrayList<>();

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("criadoEm ASC, id ASC")
    private List<NotaEncomenda> notas = new ArrayList<>();

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Exigido pelo JPA. */
    protected Encomenda() {
    }

    public Encomenda(String token, String clienteNome, String clienteEmail, String clienteWhatsapp,
                     Produto produtoBase, String descricao, String personalizacao, String corDesejada,
                     String medidasAproximadas) {
        this.token = token;
        this.clienteNome = clienteNome;
        this.clienteEmail = clienteEmail;
        this.clienteWhatsapp = clienteWhatsapp;
        this.produtoBase = produtoBase;
        this.descricao = descricao;
        this.personalizacao = personalizacao;
        this.corDesejada = corDesejada;
        this.medidasAproximadas = medidasAproximadas;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
        historico.add(new HistoricoEncomenda(this, StatusEncomenda.SOLICITADA, HistoricoEncomenda.AUTOR_CLIENTE, null));
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    /**
     * Muda o status validando a transição e registra no histórico.
     *
     * @return false se a transição não é permitida (nada é alterado)
     */
    public boolean mudarStatus(StatusEncomenda novo, String autor, String observacao) {
        if (!status.podeIrPara(novo)) {
            return false;
        }
        this.status = novo;
        this.atualizadoEm = Instant.now();
        historico.add(new HistoricoEncomenda(this, novo, autor, observacao));
        return true;
    }

    public void definirOrcamento(Orcamento orcamento) {
        this.orcamento = orcamento;
    }

    /** Substitui a estimativa e os filamentos previstos (atualiza os que já existiam, para não esbarrar na restrição única). */
    public void definirEstimativa(EstimativaCusto estimativa, Map<Filamento, BigDecimal> gramasPorFilamento) {
        this.estimativa = estimativa;
        filamentosEstimados.removeIf(f -> gramasPorFilamento.keySet().stream()
                .noneMatch(novo -> novo.getId().equals(f.getFilamento().getId())));
        gramasPorFilamento.forEach((filamento, gramas) -> filamentosEstimados.stream()
                .filter(f -> f.getFilamento().getId().equals(filamento.getId()))
                .findFirst()
                .ifPresentOrElse(f -> f.setGramas(gramas),
                        () -> filamentosEstimados.add(new FilamentoEstimado(this, filamento, gramas))));
    }

    public void adicionarImagem(ImagemEncomenda imagem) {
        imagens.add(imagem);
    }

    public void adicionarNota(String texto, String autor) {
        notas.add(new NotaEncomenda(this, texto, autor));
    }

    public Optional<Orcamento> getOrcamento() {
        return Optional.ofNullable(orcamento);
    }

    public Optional<EstimativaCusto> getEstimativa() {
        return Optional.ofNullable(estimativa);
    }

    public Long getId() {
        return id;
    }

    public String getToken() {
        return token;
    }

    public StatusEncomenda getStatus() {
        return status;
    }

    public String getClienteNome() {
        return clienteNome;
    }

    public String getClienteEmail() {
        return clienteEmail;
    }

    public String getClienteWhatsapp() {
        return clienteWhatsapp;
    }

    public Produto getProdutoBase() {
        return produtoBase;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getPersonalizacao() {
        return personalizacao;
    }

    public String getCorDesejada() {
        return corDesejada;
    }

    public String getMedidasAproximadas() {
        return medidasAproximadas;
    }

    public List<FilamentoEstimado> getFilamentosEstimados() {
        return Collections.unmodifiableList(filamentosEstimados);
    }

    public List<ImagemEncomenda> getImagens() {
        return Collections.unmodifiableList(imagens);
    }

    public List<HistoricoEncomenda> getHistorico() {
        return Collections.unmodifiableList(historico);
    }

    public List<NotaEncomenda> getNotas() {
        return Collections.unmodifiableList(notas);
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
