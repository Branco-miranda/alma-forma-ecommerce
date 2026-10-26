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

import java.time.Instant;

/** Nota interna do admin sobre uma encomenda. Nunca aparece para o cliente. */
@Entity
@Table(name = "encomendas_notas")
public class NotaEncomenda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "encomenda_id", nullable = false)
    private Encomenda encomenda;

    @Column(nullable = false, columnDefinition = "text")
    private String texto;

    @Column(nullable = false, length = 254)
    private String autor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    /** Exigido pelo JPA. */
    protected NotaEncomenda() {
    }

    NotaEncomenda(Encomenda encomenda, String texto, String autor) {
        this.encomenda = encomenda;
        this.texto = texto;
        this.autor = autor;
        this.criadoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getTexto() {
        return texto;
    }

    public String getAutor() {
        return autor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
