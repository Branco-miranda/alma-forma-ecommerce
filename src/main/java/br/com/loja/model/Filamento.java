package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Rolo de filamento em estoque (ex.: "PLA Branco"). Uma cor por peça, já que não há AMS. */
@Entity
@Table(name = "filamentos")
public class Filamento {

    public static final BigDecimal PADRAO_ESTOQUE_MINIMO = new BigDecimal("250.00");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120, unique = true)
    private String nome;

    @Column(nullable = false, length = 40)
    private String material;

    @Column(nullable = false, length = 60)
    private String cor;

    @Column(name = "preco_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal precoKg;

    @Column(name = "estoque_gramas", nullable = false, precision = 12, scale = 2)
    private BigDecimal estoqueGramas;

    /** Abaixo disso o painel avisa que é hora de comprar (migração V5). */
    @Column(name = "estoque_minimo_gramas", nullable = false, precision = 12, scale = 2)
    private BigDecimal estoqueMinimoGramas = PADRAO_ESTOQUE_MINIMO;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Exigido pelo JPA. */
    protected Filamento() {
    }

    public Filamento(String nome, String material, String cor, BigDecimal precoKg, BigDecimal estoqueGramas) {
        this.nome = nome;
        this.material = material;
        this.cor = cor;
        this.precoKg = precoKg;
        this.estoqueGramas = estoqueGramas;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    public void atualizar(String nome, String material, String cor, BigDecimal precoKg, BigDecimal estoqueGramas) {
        this.nome = nome;
        this.material = material;
        this.cor = cor;
        this.precoKg = precoKg;
        this.estoqueGramas = estoqueGramas;
    }

    public void setEstoqueMinimoGramas(BigDecimal estoqueMinimoGramas) {
        this.estoqueMinimoGramas = estoqueMinimoGramas;
    }

    public boolean isAbaixoDoMinimo() {
        return estoqueGramas.compareTo(estoqueMinimoGramas) < 0;
    }

    /** Desconta material usado na produção. Quem chama deve conferir antes se há o suficiente. */
    public void consumir(BigDecimal gramas) {
        if (estoqueGramas.compareTo(gramas) < 0) {
            throw new IllegalStateException("Estoque insuficiente do filamento " + nome);
        }
        this.estoqueGramas = estoqueGramas.subtract(gramas);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getMaterial() {
        return material;
    }

    public String getCor() {
        return cor;
    }

    public BigDecimal getPrecoKg() {
        return precoKg;
    }

    public BigDecimal getEstoqueGramas() {
        return estoqueGramas;
    }

    public BigDecimal getEstoqueMinimoGramas() {
        return estoqueMinimoGramas;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
