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
import java.math.RoundingMode;
import java.time.Instant;

/** Item comprado pronto que entra no produto (ímã, lâmpada, argola de chaveiro...). */
@Entity
@Table(name = "componentes")
public class Componente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantidade;

    @Column(name = "custo_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal custoUnitario;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    /** Exigido pelo JPA. */
    protected Componente() {
    }

    public Componente(Produto produto, String nome, BigDecimal quantidade, BigDecimal custoUnitario) {
        this.produto = produto;
        this.criadoEm = Instant.now();
        atualizar(nome, quantidade, custoUnitario);
    }

    public void atualizar(String nome, BigDecimal quantidade, BigDecimal custoUnitario) {
        this.nome = nome;
        this.quantidade = quantidade;
        this.custoUnitario = custoUnitario;
    }

    public BigDecimal getCustoTotal() {
        return quantidade.multiply(custoUnitario).setScale(2, RoundingMode.HALF_UP);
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

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public BigDecimal getCustoUnitario() {
        return custoUnitario;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
