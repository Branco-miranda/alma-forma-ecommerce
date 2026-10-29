package br.com.loja.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Produto impresso em 3D. Mapeia a tabela criada em V2 e ampliada em V3.
 * É composto por peças e componentes comprados, e vendido em 1 a 3 variantes de cor.
 */
@Entity
@Table(name = "produtos")
public class Produto {

    public static final int MAXIMO_VARIANTES = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String nome;

    @Column(nullable = false, length = 200, unique = true)
    private String slug;

    @Column(columnDefinition = "text")
    private String descricao;

    @Column(name = "preco_venda", nullable = false, precision = 12, scale = 2)
    private BigDecimal precoVenda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusProduto status = StatusProduto.RASCUNHO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Disponibilidade disponibilidade = Disponibilidade.EM_ESTOQUE;

    @Column(name = "prazo_producao_dias")
    private Integer prazoProducaoDias;

    /** Interno: nunca vai para a API pública. */
    @Column(name = "observacoes_preparo", columnDefinition = "text")
    private String observacoesPreparo;

    @Column(name = "tempo_montagem_min", nullable = false)
    private int tempoMontagemMin;

    @Column(name = "custo_embalagem", nullable = false, precision = 12, scale = 2)
    private BigDecimal custoEmbalagem = BigDecimal.ZERO;

    /** Peso do produto já embalado, em gramas (migração V7). Sem ele, o frete não é calculado. */
    @Column(name = "peso_embalado_g")
    private Integer pesoEmbaladoGramas;

    /** Medidas da embalagem pronta, em cm. */
    @Column(name = "embalagem_comprimento_cm", precision = 5, scale = 1)
    private BigDecimal embalagemComprimentoCm;

    @Column(name = "embalagem_largura_cm", precision = 5, scale = 1)
    private BigDecimal embalagemLarguraCm;

    @Column(name = "embalagem_altura_cm", precision = 5, scale = 1)
    private BigDecimal embalagemAlturaCm;

    @Enumerated(EnumType.STRING)
    @Column(name = "origem_modelo", nullable = false, length = 20)
    private OrigemModelo origemModelo = OrigemModelo.PROPRIO;

    @Column(name = "tipo_licenca", length = 120)
    private String tipoLicenca;

    @Column(name = "link_modelo", length = 2048)
    private String linkModelo;

    @Column(name = "credito_autor", length = 200)
    private String creditoAutor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    // orphanRemoval: tirar um item da lista apaga o registro dele no banco.
    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem ASC, id ASC")
    private List<ImagemProduto> imagens = new ArrayList<>();

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Peca> pecas = new ArrayList<>();

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Variante> variantes = new ArrayList<>();

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Componente> componentes = new ArrayList<>();

    /**
     * Preço digitado nos marketplaces (migração V11). O site usa o preço de venda; canal sem preço
     * aqui usa o preço sugerido (ver ProdutoMapeador).
     */
    @ElementCollection
    @CollectionTable(name = "precos_canal", joinColumns = @JoinColumn(name = "produto_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "canal", length = 20)
    @Column(name = "preco", nullable = false, precision = 12, scale = 2)
    private Map<Canal, BigDecimal> precosCanal = new EnumMap<>(Canal.class);

    /** Exigido pelo JPA. */
    protected Produto() {
    }

    public Produto(String nome, String slug) {
        this.nome = nome;
        this.slug = slug;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    /** Força a atualização de atualizado_em quando só itens relacionados mudaram. */
    public void marcarAtualizado() {
        this.atualizadoEm = Instant.now();
    }

    /** Tempo de impressão de uma unidade do produto: soma de tempo × quantidade de cada peça. */
    public int getTempoImpressaoTotalMin() {
        return pecas.stream().mapToInt(peca -> peca.getTempoImpressaoMin() * peca.getQuantidade()).sum();
    }

    /** true se tem peso e as três medidas da embalagem: o mínimo para cotar o frete. */
    public boolean temDadosDeFrete() {
        return pesoEmbaladoGramas != null && embalagemComprimentoCm != null && embalagemLarguraCm != null
                && embalagemAlturaCm != null;
    }

    /** Preço digitado no marketplace, se houver. */
    public Optional<BigDecimal> precoDigitadoNo(Canal canal) {
        return Optional.ofNullable(precosCanal.get(canal));
    }

    /** Troca todos os preços dos marketplaces de uma vez; canal fora do mapa volta a usar o sugerido. */
    public void definirPrecosCanal(Map<Canal, BigDecimal> precos) {
        precosCanal.clear();
        precosCanal.putAll(precos);
    }

    public Optional<ImagemProduto> getImagemPrincipal() {
        return imagens.stream().filter(ImagemProduto::isPrincipal).findFirst();
    }

    public void adicionarImagem(ImagemProduto imagem) {
        imagens.add(imagem);
    }

    public void removerImagem(ImagemProduto imagem) {
        imagens.remove(imagem);
    }

    public void adicionarPeca(Peca peca) {
        pecas.add(peca);
    }

    public void removerPeca(Peca peca) {
        pecas.remove(peca);
    }

    public void adicionarVariante(Variante variante) {
        variantes.add(variante);
    }

    public void removerVariante(Variante variante) {
        variantes.remove(variante);
    }

    public void adicionarComponente(Componente componente) {
        componentes.add(componente);
    }

    public void removerComponente(Componente componente) {
        componentes.remove(componente);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public BigDecimal getPrecoVenda() {
        return precoVenda;
    }

    public void setPrecoVenda(BigDecimal precoVenda) {
        this.precoVenda = precoVenda;
    }

    public StatusProduto getStatus() {
        return status;
    }

    public void setStatus(StatusProduto status) {
        this.status = status;
    }

    public Disponibilidade getDisponibilidade() {
        return disponibilidade;
    }

    public void setDisponibilidade(Disponibilidade disponibilidade) {
        this.disponibilidade = disponibilidade;
    }

    public Integer getPrazoProducaoDias() {
        return prazoProducaoDias;
    }

    public void setPrazoProducaoDias(Integer prazoProducaoDias) {
        this.prazoProducaoDias = prazoProducaoDias;
    }

    public String getObservacoesPreparo() {
        return observacoesPreparo;
    }

    public void setObservacoesPreparo(String observacoesPreparo) {
        this.observacoesPreparo = observacoesPreparo;
    }

    public int getTempoMontagemMin() {
        return tempoMontagemMin;
    }

    public void setTempoMontagemMin(int tempoMontagemMin) {
        this.tempoMontagemMin = tempoMontagemMin;
    }

    public BigDecimal getCustoEmbalagem() {
        return custoEmbalagem;
    }

    public void setCustoEmbalagem(BigDecimal custoEmbalagem) {
        this.custoEmbalagem = custoEmbalagem;
    }

    public Integer getPesoEmbaladoGramas() {
        return pesoEmbaladoGramas;
    }

    public void setPesoEmbaladoGramas(Integer pesoEmbaladoGramas) {
        this.pesoEmbaladoGramas = pesoEmbaladoGramas;
    }

    public BigDecimal getEmbalagemComprimentoCm() {
        return embalagemComprimentoCm;
    }

    public void setEmbalagemComprimentoCm(BigDecimal embalagemComprimentoCm) {
        this.embalagemComprimentoCm = embalagemComprimentoCm;
    }

    public BigDecimal getEmbalagemLarguraCm() {
        return embalagemLarguraCm;
    }

    public void setEmbalagemLarguraCm(BigDecimal embalagemLarguraCm) {
        this.embalagemLarguraCm = embalagemLarguraCm;
    }

    public BigDecimal getEmbalagemAlturaCm() {
        return embalagemAlturaCm;
    }

    public void setEmbalagemAlturaCm(BigDecimal embalagemAlturaCm) {
        this.embalagemAlturaCm = embalagemAlturaCm;
    }

    public OrigemModelo getOrigemModelo() {
        return origemModelo;
    }

    public void setOrigemModelo(OrigemModelo origemModelo) {
        this.origemModelo = origemModelo;
    }

    public String getTipoLicenca() {
        return tipoLicenca;
    }

    public void setTipoLicenca(String tipoLicenca) {
        this.tipoLicenca = tipoLicenca;
    }

    public String getLinkModelo() {
        return linkModelo;
    }

    public void setLinkModelo(String linkModelo) {
        this.linkModelo = linkModelo;
    }

    public String getCreditoAutor() {
        return creditoAutor;
    }

    public void setCreditoAutor(String creditoAutor) {
        this.creditoAutor = creditoAutor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    /** Listas somente leitura. Para alterar, use os métodos do produto. */
    public List<ImagemProduto> getImagens() {
        return Collections.unmodifiableList(imagens);
    }

    public List<Peca> getPecas() {
        return Collections.unmodifiableList(pecas);
    }

    public List<Variante> getVariantes() {
        return Collections.unmodifiableList(variantes);
    }

    public List<Componente> getComponentes() {
        return Collections.unmodifiableList(componentes);
    }
}
