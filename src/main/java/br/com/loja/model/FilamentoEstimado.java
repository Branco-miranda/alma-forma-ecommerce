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

/** Filamento e gramas previstos na estimativa de custo de uma encomenda. */
@Entity
@Table(name = "encomendas_filamentos")
public class FilamentoEstimado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "encomenda_id", nullable = false)
    private Encomenda encomenda;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "filamento_id", nullable = false)
    private Filamento filamento;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal gramas;

    /** Exigido pelo JPA. */
    protected FilamentoEstimado() {
    }

    FilamentoEstimado(Encomenda encomenda, Filamento filamento, BigDecimal gramas) {
        this.encomenda = encomenda;
        this.filamento = filamento;
        this.gramas = gramas;
    }

    public Long getId() {
        return id;
    }

    public Filamento getFilamento() {
        return filamento;
    }

    public BigDecimal getGramas() {
        return gramas;
    }

    void setGramas(BigDecimal gramas) {
        this.gramas = gramas;
    }
}
