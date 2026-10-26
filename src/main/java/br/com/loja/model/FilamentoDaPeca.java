package br.com.loja.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Em uma variante, qual filamento (cor) é usado para imprimir uma peça. */
@Entity
@Table(name = "variantes_filamentos")
public class FilamentoDaPeca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variante_id", nullable = false)
    private Variante variante;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "peca_id", nullable = false)
    private Peca peca;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "filamento_id", nullable = false)
    private Filamento filamento;

    /** Exigido pelo JPA. */
    protected FilamentoDaPeca() {
    }

    FilamentoDaPeca(Variante variante, Peca peca, Filamento filamento) {
        this.variante = variante;
        this.peca = peca;
        this.filamento = filamento;
    }

    public Long getId() {
        return id;
    }

    public Variante getVariante() {
        return variante;
    }

    public Peca getPeca() {
        return peca;
    }

    public Filamento getFilamento() {
        return filamento;
    }

    void setFilamento(Filamento filamento) {
        this.filamento = filamento;
    }
}
