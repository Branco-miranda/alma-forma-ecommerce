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

/** Uma mudança de status do pedido: para qual status, quando e quem mudou. */
@Entity
@Table(name = "pedidos_historico")
public class HistoricoPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPedido status;

    /** E-mail do admin, "cliente" ou "sistema". */
    @Column(nullable = false, length = 254)
    private String autor;

    @Column(length = 500)
    private String observacao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    /** Exigido pelo JPA. */
    protected HistoricoPedido() {
    }

    HistoricoPedido(Pedido pedido, StatusPedido status, String autor, String observacao) {
        this.pedido = pedido;
        this.status = status;
        this.autor = autor;
        this.observacao = observacao;
        this.criadoEm = Instant.now();
    }

    public StatusPedido getStatus() {
        return status;
    }

    public String getAutor() {
        return autor;
    }

    public String getObservacao() {
        return observacao;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
