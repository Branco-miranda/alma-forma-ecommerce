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

/** Item da fila de produção: imprimir N unidades de uma variante. */
@Entity
@Table(name = "fila_producao")
public class ItemFila {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variante_id", nullable = false)
    private Variante variante;

    @Column(nullable = false)
    private int quantidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigemItemFila origem;

    @Column(nullable = false)
    private int posicao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    /** Exigido pelo JPA. */
    protected ItemFila() {
    }

    public ItemFila(Variante variante, int quantidade, OrigemItemFila origem, int posicao) {
        this.variante = variante;
        this.quantidade = quantidade;
        this.origem = origem;
        this.posicao = posicao;
        this.criadoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Variante getVariante() {
        return variante;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public OrigemItemFila getOrigem() {
        return origem;
    }

    public int getPosicao() {
        return posicao;
    }

    public void setPosicao(int posicao) {
        this.posicao = posicao;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
