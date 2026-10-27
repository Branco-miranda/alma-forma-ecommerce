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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Tentativa de pagamento aberta no gateway para um pedido ou para o sinal de uma encomenda. Guarda só
 * IDs do gateway, status e valor: dados de cartão e do pagador nunca passam pela loja.
 */
@Entity
@Table(name = "cobrancas")
public class Cobranca {

    public static final String GATEWAY_MERCADO_PAGO = "MERCADO_PAGO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", updatable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "encomenda_id", updatable = false)
    private Encomenda encomenda;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String referencia;

    @Column(nullable = false, length = 20, updatable = false)
    private String gateway;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private MetodoPagamento metodo;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusCobranca status = StatusCobranca.PENDENTE;

    @Column(name = "status_detalhe", length = 80)
    private String statusDetalhe;

    @Column(name = "checkout_id", length = 100)
    private String checkoutId;

    @Column(name = "url_pagamento", length = 500)
    private String urlPagamento;

    @Column(name = "pagamento_id", length = 40)
    private String pagamentoId;

    @Column(name = "pagar_ate", nullable = false, updatable = false)
    private Instant pagarAte;

    @Column(name = "aprovado_em")
    private Instant aprovadoEm;

    @Column(name = "reembolso_valor", precision = 12, scale = 2)
    private BigDecimal reembolsoValor;

    @Column(name = "reembolso_observacao", length = 500)
    private String reembolsoObservacao;

    @Column(name = "reembolsado_por", length = 254)
    private String reembolsadoPor;

    @Column(name = "reembolsado_em")
    private Instant reembolsadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Exigido pelo JPA. */
    protected Cobranca() {
    }

    private Cobranca(Pedido pedido, Encomenda encomenda, String referencia, MetodoPagamento metodo, BigDecimal valor,
                     Instant pagarAte) {
        this.pedido = pedido;
        this.encomenda = encomenda;
        this.referencia = referencia;
        this.gateway = GATEWAY_MERCADO_PAGO;
        this.metodo = metodo;
        this.valor = valor;
        this.pagarAte = pagarAte;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
    }

    public static Cobranca doPedido(Pedido pedido, String referencia, MetodoPagamento metodo, BigDecimal valor,
                                    Instant pagarAte) {
        return new Cobranca(pedido, null, referencia, metodo, valor, pagarAte);
    }

    public static Cobranca doSinal(Encomenda encomenda, String referencia, MetodoPagamento metodo, BigDecimal valor,
                                   Instant pagarAte) {
        return new Cobranca(null, encomenda, referencia, metodo, valor, pagarAte);
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    /** A página de pagamento foi aberta no gateway. */
    public void definirCheckout(String checkoutId, String urlPagamento) {
        this.checkoutId = checkoutId;
        this.urlPagamento = urlPagamento;
    }

    /** Novo status vindo do gateway (já conferido na API dele). */
    public void registrarPagamento(String pagamentoId, StatusCobranca novo, String detalhe) {
        this.pagamentoId = pagamentoId;
        if (novo == StatusCobranca.APROVADA && status != StatusCobranca.APROVADA) {
            this.aprovadoEm = Instant.now();
        }
        this.status = novo;
        this.statusDetalhe = detalhe;
    }

    /** O cliente trocou de método, o valor mudou ou o pedido acabou: esta página não deve mais ser usada. */
    public void cancelar(String motivo) {
        this.status = StatusCobranca.CANCELADA;
        this.statusDetalhe = motivo;
    }

    /** O reembolso é feito no painel do gateway; aqui fica só o registro. */
    public void registrarReembolso(BigDecimal valor, String observacao, String autor) {
        this.reembolsoValor = valor;
        this.reembolsoObservacao = observacao;
        this.reembolsadoPor = autor;
        this.reembolsadoEm = Instant.now();
        this.status = StatusCobranca.REEMBOLSADA;
    }

    public boolean isReembolsoRegistrado() {
        return reembolsadoEm != null;
    }

    public boolean isDoPedido() {
        return pedido != null;
    }

    public Long getId() {
        return id;
    }

    public Pedido getPedido() {
        return pedido;
    }

    public Encomenda getEncomenda() {
        return encomenda;
    }

    public String getReferencia() {
        return referencia;
    }

    public String getGateway() {
        return gateway;
    }

    public MetodoPagamento getMetodo() {
        return metodo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public StatusCobranca getStatus() {
        return status;
    }

    public String getStatusDetalhe() {
        return statusDetalhe;
    }

    public String getCheckoutId() {
        return checkoutId;
    }

    public String getUrlPagamento() {
        return urlPagamento;
    }

    public String getPagamentoId() {
        return pagamentoId;
    }

    public Instant getPagarAte() {
        return pagarAte;
    }

    public Instant getAprovadoEm() {
        return aprovadoEm;
    }

    public BigDecimal getReembolsoValor() {
        return reembolsoValor;
    }

    public String getReembolsoObservacao() {
        return reembolsoObservacao;
    }

    public String getReembolsadoPor() {
        return reembolsadoPor;
    }

    public Instant getReembolsadoEm() {
        return reembolsadoEm;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
