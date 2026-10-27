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

/**
 * Item da fila de produção: imprimir N unidades de uma variante do catálogo, OU uma encomenda
 * personalizada (exatamente um dos dois; garantido por CHECK no banco).
 */
@Entity
@Table(name = "fila_producao")
public class ItemFila {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variante_id")
    private Variante variante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "encomenda_id")
    private Encomenda encomenda;

    /** Preenchido quando o item veio de um pedido pago (item sob encomenda). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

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

    /** Uma encomenda entra na fila como um único trabalho (quantidade 1), com origem ENCOMENDA. */
    public static ItemFila paraEncomenda(Encomenda encomenda, int posicao) {
        ItemFila item = new ItemFila(null, 1, OrigemItemFila.ENCOMENDA, posicao);
        item.encomenda = encomenda;
        return item;
    }

    /** Item sob encomenda de um pedido pago: a variante, na quantidade comprada, com origem PEDIDO. */
    public static ItemFila paraPedido(Pedido pedido, Variante variante, int quantidade, int posicao) {
        ItemFila item = new ItemFila(variante, quantidade, OrigemItemFila.PEDIDO, posicao);
        item.pedido = pedido;
        return item;
    }

    public Long getId() {
        return id;
    }

    /** Null quando o item não veio de um pedido. */
    public Pedido getPedido() {
        return pedido;
    }

    /** Null quando o item é uma encomenda. */
    public Variante getVariante() {
        return variante;
    }

    /** Null quando o item é uma variante do catálogo. */
    public Encomenda getEncomenda() {
        return encomenda;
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
