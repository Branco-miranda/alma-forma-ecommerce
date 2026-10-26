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

/** Imagem de referência enviada pelo cliente. Só o admin acessa (não é servida em /imagens). */
@Entity
@Table(name = "encomendas_imagens")
public class ImagemEncomenda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "encomenda_id", nullable = false)
    private Encomenda encomenda;

    @Column(nullable = false, length = 300, unique = true)
    private String chave;

    @Column(name = "tipo_conteudo", nullable = false, length = 50)
    private String tipoConteudo;

    @Column(name = "tamanho_bytes", nullable = false)
    private long tamanhoBytes;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    /** Exigido pelo JPA. */
    protected ImagemEncomenda() {
    }

    public ImagemEncomenda(Encomenda encomenda, String chave, String tipoConteudo, long tamanhoBytes) {
        this.encomenda = encomenda;
        this.chave = chave;
        this.tipoConteudo = tipoConteudo;
        this.tamanhoBytes = tamanhoBytes;
        this.criadoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getChave() {
        return chave;
    }

    public String getTipoConteudo() {
        return tipoConteudo;
    }

    public long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
