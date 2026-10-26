package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Uma peça impressa que compõe o produto (ex.: "Cúpula" e "Base" de um abajur).
 * Os dados valem para UMA unidade da peça; {@code quantidade} diz quantas vão em cada produto.
 */
@Entity
@Table(name = "pecas")
public class Peca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "tempo_impressao_min", nullable = false)
    private int tempoImpressaoMin;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal gramas;

    @Column(name = "largura_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal larguraMm;

    @Column(name = "profundidade_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal profundidadeMm;

    @Column(name = "altura_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal alturaMm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    /** Exigido pelo JPA. */
    protected Peca() {
    }

    public Peca(Produto produto, String nome, int quantidade, int tempoImpressaoMin, BigDecimal gramas,
                BigDecimal larguraMm, BigDecimal profundidadeMm, BigDecimal alturaMm) {
        this.produto = produto;
        this.criadoEm = Instant.now();
        atualizar(nome, quantidade, tempoImpressaoMin, gramas, larguraMm, profundidadeMm, alturaMm);
    }

    public void atualizar(String nome, int quantidade, int tempoImpressaoMin, BigDecimal gramas,
                          BigDecimal larguraMm, BigDecimal profundidadeMm, BigDecimal alturaMm) {
        this.nome = nome;
        this.quantidade = quantidade;
        this.tempoImpressaoMin = tempoImpressaoMin;
        this.gramas = gramas;
        this.larguraMm = larguraMm;
        this.profundidadeMm = profundidadeMm;
        this.alturaMm = alturaMm;
    }

    /** Confere eixo a eixo, na orientação cadastrada (largura x profundidade x altura). */
    public boolean cabeNoVolume(Configuracao configuracao) {
        return larguraMm.compareTo(configuracao.getVolumeLarguraMm()) <= 0
                && profundidadeMm.compareTo(configuracao.getVolumeProfundidadeMm()) <= 0
                && alturaMm.compareTo(configuracao.getVolumeAlturaMm()) <= 0;
    }

    public Long getId() {
        return id;
    }

    public Produto getProduto() {
        return produto;
    }

    public String getNome() {
        return nome;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public int getTempoImpressaoMin() {
        return tempoImpressaoMin;
    }

    public BigDecimal getGramas() {
        return gramas;
    }

    public BigDecimal getLarguraMm() {
        return larguraMm;
    }

    public BigDecimal getProfundidadeMm() {
        return profundidadeMm;
    }

    public BigDecimal getAlturaMm() {
        return alturaMm;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
