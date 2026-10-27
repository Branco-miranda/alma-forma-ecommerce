package br.com.loja.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pedido feito no checkout da vitrine (como convidado). O status só muda por {@link #mudarStatus},
 * que valida a transição e grava o histórico.
 */
@Entity
@Table(name = "pedidos")
public class Pedido {

    public static final String AUTOR_CLIENTE = "cliente";
    public static final String AUTOR_SISTEMA = "sistema";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPedido status = StatusPedido.AGUARDANDO_PAGAMENTO;

    @Column(name = "cliente_nome", nullable = false, length = 120)
    private String clienteNome;

    @Column(name = "cliente_email", nullable = false, length = 254)
    private String clienteEmail;

    @Column(name = "cliente_whatsapp", nullable = false, length = 30)
    private String clienteWhatsapp;

    @Embedded
    private Endereco endereco;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "frete_valor", nullable = false, precision = 12, scale = 2)
    private BigDecimal freteValor;

    @Column(name = "frete_prazo_dias", nullable = false)
    private int fretePrazoDias;

    /** Serviço escolhido no checkout (ex.: "Correios PAC"): é o que o admin compra no Melhor Envio. */
    @Column(name = "frete_servico", nullable = false, length = 120)
    private String freteServico;

    @Column(name = "frete_codigo", nullable = false, length = 30)
    private String freteCodigo;

    @Enumerated(EnumType.STRING)
    @Column(name = "frete_origem", nullable = false, length = 20)
    private OrigemFrete freteOrigem;

    @Column(name = "frete_gratis", nullable = false)
    private boolean freteGratis;

    /** Caixa usada na cotação (migração V7), para emitir a etiqueta com os mesmos dados. */
    @Column(name = "pacote_peso_g")
    private Integer pacotePesoGramas;

    @Column(name = "pacote_comprimento_cm", precision = 6, scale = 1)
    private BigDecimal pacoteComprimentoCm;

    @Column(name = "pacote_largura_cm", precision = 6, scale = 1)
    private BigDecimal pacoteLarguraCm;

    @Column(name = "pacote_altura_cm", precision = 6, scale = 1)
    private BigDecimal pacoteAlturaCm;

    @Column(name = "prazo_producao_dias", nullable = false)
    private int prazoProducaoDias;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "data_estimada_entrega", nullable = false)
    private LocalDate dataEstimadaEntrega;

    @Column(name = "pagar_ate")
    private Instant pagarAte;

    @Column(name = "codigo_rastreio", length = 60)
    private String codigoRastreio;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ItemPedido> itens = new ArrayList<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("criadoEm ASC, id ASC")
    private List<HistoricoPedido> historico = new ArrayList<>();

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Exigido pelo JPA. */
    protected Pedido() {
    }

    public Pedido(String token, String clienteNome, String clienteEmail, String clienteWhatsapp, Endereco endereco,
                  Instant pagarAte) {
        this.token = token;
        this.clienteNome = clienteNome;
        this.clienteEmail = clienteEmail;
        this.clienteWhatsapp = clienteWhatsapp;
        this.endereco = endereco;
        this.pagarAte = pagarAte;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
        historico.add(new HistoricoPedido(this, StatusPedido.AGUARDANDO_PAGAMENTO, AUTOR_CLIENTE, null));
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    public void adicionarItem(Variante variante, int quantidade, int estoqueReservado) {
        ItemPedido item = new ItemPedido(this, variante, quantidade, estoqueReservado);
        itens.add(item);
        subtotal = subtotal.add(item.getSubtotal());
    }

    /** Define frete e prazos, e recalcula o total. */
    public void definirEntrega(BigDecimal freteValor, int fretePrazoDias, int prazoProducaoDias, LocalDate dataEstimada) {
        this.freteValor = freteValor;
        this.fretePrazoDias = fretePrazoDias;
        this.prazoProducaoDias = prazoProducaoDias;
        this.dataEstimadaEntrega = dataEstimada;
        this.total = subtotal.add(freteValor);
    }

    /** Guarda qual frete foi escolhido e a caixa usada no cálculo. */
    public void registrarFrete(String servico, String codigo, OrigemFrete origem, boolean gratis, int pesoGramas,
                               BigDecimal comprimentoCm, BigDecimal larguraCm, BigDecimal alturaCm) {
        this.freteServico = servico;
        this.freteCodigo = codigo;
        this.freteOrigem = origem;
        this.freteGratis = gratis;
        this.pacotePesoGramas = pesoGramas;
        this.pacoteComprimentoCm = comprimentoCm;
        this.pacoteLarguraCm = larguraCm;
        this.pacoteAlturaCm = alturaCm;
    }

    /** O admin mudou valor ou prazo: o frete deixa de ser o cotado (o serviço continua o escolhido). */
    public void marcarFreteManual() {
        this.freteOrigem = OrigemFrete.MANUAL;
        this.freteGratis = false;
    }

    /**
     * Muda o status validando a transição e registra no histórico.
     *
     * @return false se a transição não é permitida (nada é alterado)
     */
    public boolean mudarStatus(StatusPedido novo, String autor, String observacao) {
        if (!status.podeIrPara(novo)) {
            return false;
        }
        this.status = novo;
        this.atualizadoEm = Instant.now();
        if (novo != StatusPedido.AGUARDANDO_PAGAMENTO) {
            this.pagarAte = null; // pago ou cancelado: não expira mais
        }
        historico.add(new HistoricoPedido(this, novo, autor, observacao));
        return true;
    }

    public void setCodigoRastreio(String codigoRastreio) {
        this.codigoRastreio = codigoRastreio;
    }

    public Long getId() {
        return id;
    }

    public String getToken() {
        return token;
    }

    public StatusPedido getStatus() {
        return status;
    }

    public String getClienteNome() {
        return clienteNome;
    }

    public String getClienteEmail() {
        return clienteEmail;
    }

    public String getClienteWhatsapp() {
        return clienteWhatsapp;
    }

    public Endereco getEndereco() {
        return endereco;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getFreteValor() {
        return freteValor;
    }

    public int getFretePrazoDias() {
        return fretePrazoDias;
    }

    public String getFreteServico() {
        return freteServico;
    }

    public String getFreteCodigo() {
        return freteCodigo;
    }

    public OrigemFrete getFreteOrigem() {
        return freteOrigem;
    }

    public boolean isFreteGratis() {
        return freteGratis;
    }

    public Integer getPacotePesoGramas() {
        return pacotePesoGramas;
    }

    public BigDecimal getPacoteComprimentoCm() {
        return pacoteComprimentoCm;
    }

    public BigDecimal getPacoteLarguraCm() {
        return pacoteLarguraCm;
    }

    public BigDecimal getPacoteAlturaCm() {
        return pacoteAlturaCm;
    }

    public int getPrazoProducaoDias() {
        return prazoProducaoDias;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public LocalDate getDataEstimadaEntrega() {
        return dataEstimadaEntrega;
    }

    public Instant getPagarAte() {
        return pagarAte;
    }

    public String getCodigoRastreio() {
        return codigoRastreio;
    }

    public List<ItemPedido> getItens() {
        return Collections.unmodifiableList(itens);
    }

    public List<HistoricoPedido> getHistorico() {
        return Collections.unmodifiableList(historico);
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
