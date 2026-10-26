package br.com.loja.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Variante de cor de um produto (ex.: "Branco e marrom"). Custo e estoque de peças prontas são
 * por variante, porque cada uma usa filamentos diferentes.
 */
@Entity
@Table(name = "variantes")
public class Variante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 60, unique = true)
    private String sku;

    @Column(nullable = false)
    private int estoque;

    @OneToMany(mappedBy = "variante", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<FilamentoDaPeca> filamentos = new ArrayList<>();

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Exigido pelo JPA. */
    protected Variante() {
    }

    public Variante(Produto produto, String nome, String sku) {
        this.produto = produto;
        this.nome = nome;
        this.sku = sku;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    public Optional<Filamento> filamentoDa(Peca peca) {
        return mapeamentoDa(peca).map(FilamentoDaPeca::getFilamento);
    }

    /**
     * Define o filamento de uma peça. Se a peça já tinha filamento, só troca o filamento (em vez de
     * apagar e recriar), para não esbarrar na restrição única (variante, peça) do banco.
     */
    public void definirFilamento(Peca peca, Filamento filamento) {
        mapeamentoDa(peca).ifPresentOrElse(
                mapeamento -> mapeamento.setFilamento(filamento),
                () -> filamentos.add(new FilamentoDaPeca(this, peca, filamento)));
    }

    /** Remove os filamentos de peças que não estão na lista. */
    public void manterSomenteFilamentosDe(Collection<Peca> pecas) {
        filamentos.removeIf(mapeamento -> pecas.stream().noneMatch(peca -> mesmaPeca(peca, mapeamento.getPeca())));
    }

    public void removerFilamentoDa(Peca peca) {
        filamentos.removeIf(mapeamento -> mesmaPeca(peca, mapeamento.getPeca()));
    }

    public void adicionarEstoque(int quantidade) {
        this.estoque += quantidade;
    }

    private Optional<FilamentoDaPeca> mapeamentoDa(Peca peca) {
        return filamentos.stream().filter(mapeamento -> mesmaPeca(peca, mapeamento.getPeca())).findFirst();
    }

    private static boolean mesmaPeca(Peca a, Peca b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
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

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public int getEstoque() {
        return estoque;
    }

    public List<FilamentoDaPeca> getFilamentos() {
        return Collections.unmodifiableList(filamentos);
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
