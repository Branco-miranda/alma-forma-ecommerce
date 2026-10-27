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

import java.math.BigDecimal;

/**
 * Item do pedido. Nome, SKU, preço e disponibilidade são COPIADOS no momento da compra: mudar o
 * produto depois não altera pedidos já feitos.
 */
@Entity
@Table(name = "pedidos_itens")
public class ItemPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    /** Pode ficar nulo se a variante for excluída do catálogo depois. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variante_id")
    private Variante variante;

    @Column(nullable = false, length = 60)
    private String sku;

    @Column(name = "produto_nome", nullable = false, length = 200)
    private String produtoNome;

    @Column(name = "variante_nome", nullable = false, length = 120)
    private String varianteNome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Disponibilidade disponibilidade;

    @Column(name = "prazo_producao_dias")
    private Integer prazoProducaoDias;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "preco_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precoUnitario;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "estoque_reservado", nullable = false)
    private int estoqueReservado;

    /** Exigido pelo JPA. */
    protected ItemPedido() {
    }

    ItemPedido(Pedido pedido, Variante variante, int quantidade, int estoqueReservado) {
        Produto produto = variante.getProduto();
        this.pedido = pedido;
        this.variante = variante;
        this.sku = variante.getSku();
        this.produtoNome = produto.getNome();
        this.varianteNome = variante.getNome();
        this.disponibilidade = produto.getDisponibilidade();
        this.prazoProducaoDias = produto.getPrazoProducaoDias();
        this.quantidade = quantidade;
        this.precoUnitario = produto.getPrecoVenda();
        this.subtotal = precoUnitario.multiply(BigDecimal.valueOf(quantidade));
        this.estoqueReservado = estoqueReservado;
    }

    /** Marca a reserva como devolvida ao estoque (pedido cancelado). */
    public void zerarReserva() {
        this.estoqueReservado = 0;
    }

    public Long getId() {
        return id;
    }

    public Pedido getPedido() {
        return pedido;
    }

    public Variante getVariante() {
        return variante;
    }

    public String getSku() {
        return sku;
    }

    public String getProdutoNome() {
        return produtoNome;
    }

    public String getVarianteNome() {
        return varianteNome;
    }

    public Disponibilidade getDisponibilidade() {
        return disponibilidade;
    }

    public Integer getPrazoProducaoDias() {
        return prazoProducaoDias;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public BigDecimal getPrecoUnitario() {
        return precoUnitario;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public int getEstoqueReservado() {
        return estoqueReservado;
    }
}
