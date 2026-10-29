package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Parâmetros usados no cálculo de custo. Existe uma única linha (id = 1), criada pela migração V3.
 * Percentuais são números de 0 a 100 (10.00 = 10%).
 */
@Entity
@Table(name = "configuracoes")
public class Configuracao {

    public static final int ID_UNICO = 1;

    @Id
    private Integer id;

    @Column(name = "potencia_media_w", nullable = false, precision = 8, scale = 2)
    private BigDecimal potenciaMediaW;

    @Column(name = "preco_kwh", nullable = false, precision = 12, scale = 2)
    private BigDecimal precoKwh;

    @Column(name = "volume_largura_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal volumeLarguraMm;

    @Column(name = "volume_profundidade_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal volumeProfundidadeMm;

    @Column(name = "volume_altura_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal volumeAlturaMm;

    @Column(name = "valor_hora_maquina", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorHoraMaquina;

    @Column(name = "valor_hora_mao_de_obra", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorHoraMaoDeObra;

    @Column(name = "percentual_falhas", nullable = false, precision = 5, scale = 2)
    private BigDecimal percentualFalhas;

    @Column(name = "percentual_imposto", nullable = false, precision = 5, scale = 2)
    private BigDecimal percentualImposto;

    // A "% de taxa" saiu na migração V11: virou a comissão do canal Site (ver CanalVenda).

    @Column(name = "margem_alvo", nullable = false, precision = 5, scale = 2)
    private BigDecimal margemAlvo;

    /** Sinal sugerido nos orçamentos de encomendas (migração V4). */
    @Column(name = "percentual_sinal_padrao", nullable = false, precision = 5, scale = 2)
    private BigDecimal percentualSinalPadrao;

    /** Frete grátis (migração V7): a opção mais barata sai de graça a partir deste valor de produtos. */
    @Column(name = "frete_gratis_ativo", nullable = false)
    private boolean freteGratisAtivo;

    @Column(name = "frete_gratis_acima", nullable = false, precision = 12, scale = 2)
    private BigDecimal freteGratisAcima;

    /** Dias úteis para embalar e postar um item de pronta entrega. */
    @Column(name = "preparo_pronta_entrega_dias", nullable = false)
    private int preparoProntaEntregaDias;

    /** Minutos para pagar antes de o pedido ser cancelado e a reserva voltar ao estoque. */
    @Column(name = "expiracao_reserva_minutos", nullable = false)
    private int expiracaoReservaMinutos;

    /** Máximo de parcelas no cartão (migração V8); 1 = só à vista. */
    @Column(name = "parcelas_maximas", nullable = false)
    private int parcelasMaximas;

    /** Estoque enviado aos canais (CSV do Bling) para itens sob encomenda, que não têm peça pronta (migração V11). */
    @Column(name = "estoque_canais_sob_encomenda", nullable = false)
    private int estoqueCanaisSobEncomenda;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    // Dados da empresa (migração V10): rodapé e páginas legais. Vazios até o admin preencher.

    @Column(name = "empresa_razao_social", length = 150)
    private String empresaRazaoSocial;

    @Column(name = "empresa_cnpj", length = 14)
    private String empresaCnpj;

    @Column(name = "empresa_email", length = 254)
    private String empresaEmail;

    @Column(name = "empresa_whatsapp", length = 13)
    private String empresaWhatsapp;

    @Column(name = "empresa_endereco", length = 300)
    private String empresaEndereco;

    public Configuracao() {
        this.id = ID_UNICO;
        this.atualizadoEm = Instant.now();
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    public Integer getId() {
        return id;
    }

    public BigDecimal getPotenciaMediaW() {
        return potenciaMediaW;
    }

    public void setPotenciaMediaW(BigDecimal potenciaMediaW) {
        this.potenciaMediaW = potenciaMediaW;
    }

    public BigDecimal getPrecoKwh() {
        return precoKwh;
    }

    public void setPrecoKwh(BigDecimal precoKwh) {
        this.precoKwh = precoKwh;
    }

    public BigDecimal getVolumeLarguraMm() {
        return volumeLarguraMm;
    }

    public void setVolumeLarguraMm(BigDecimal volumeLarguraMm) {
        this.volumeLarguraMm = volumeLarguraMm;
    }

    public BigDecimal getVolumeProfundidadeMm() {
        return volumeProfundidadeMm;
    }

    public void setVolumeProfundidadeMm(BigDecimal volumeProfundidadeMm) {
        this.volumeProfundidadeMm = volumeProfundidadeMm;
    }

    public BigDecimal getVolumeAlturaMm() {
        return volumeAlturaMm;
    }

    public void setVolumeAlturaMm(BigDecimal volumeAlturaMm) {
        this.volumeAlturaMm = volumeAlturaMm;
    }

    public BigDecimal getValorHoraMaquina() {
        return valorHoraMaquina;
    }

    public void setValorHoraMaquina(BigDecimal valorHoraMaquina) {
        this.valorHoraMaquina = valorHoraMaquina;
    }

    public BigDecimal getValorHoraMaoDeObra() {
        return valorHoraMaoDeObra;
    }

    public void setValorHoraMaoDeObra(BigDecimal valorHoraMaoDeObra) {
        this.valorHoraMaoDeObra = valorHoraMaoDeObra;
    }

    public BigDecimal getPercentualFalhas() {
        return percentualFalhas;
    }

    public void setPercentualFalhas(BigDecimal percentualFalhas) {
        this.percentualFalhas = percentualFalhas;
    }

    public BigDecimal getPercentualImposto() {
        return percentualImposto;
    }

    public void setPercentualImposto(BigDecimal percentualImposto) {
        this.percentualImposto = percentualImposto;
    }

    public BigDecimal getMargemAlvo() {
        return margemAlvo;
    }

    public void setMargemAlvo(BigDecimal margemAlvo) {
        this.margemAlvo = margemAlvo;
    }

    public BigDecimal getPercentualSinalPadrao() {
        return percentualSinalPadrao;
    }

    public void setPercentualSinalPadrao(BigDecimal percentualSinalPadrao) {
        this.percentualSinalPadrao = percentualSinalPadrao;
    }

    public boolean isFreteGratisAtivo() {
        return freteGratisAtivo;
    }

    public void setFreteGratisAtivo(boolean freteGratisAtivo) {
        this.freteGratisAtivo = freteGratisAtivo;
    }

    public BigDecimal getFreteGratisAcima() {
        return freteGratisAcima;
    }

    public void setFreteGratisAcima(BigDecimal freteGratisAcima) {
        this.freteGratisAcima = freteGratisAcima;
    }

    public int getPreparoProntaEntregaDias() {
        return preparoProntaEntregaDias;
    }

    public void setPreparoProntaEntregaDias(int preparoProntaEntregaDias) {
        this.preparoProntaEntregaDias = preparoProntaEntregaDias;
    }

    public int getExpiracaoReservaMinutos() {
        return expiracaoReservaMinutos;
    }

    public void setExpiracaoReservaMinutos(int expiracaoReservaMinutos) {
        this.expiracaoReservaMinutos = expiracaoReservaMinutos;
    }

    public int getParcelasMaximas() {
        return parcelasMaximas;
    }

    public void setParcelasMaximas(int parcelasMaximas) {
        this.parcelasMaximas = parcelasMaximas;
    }

    public int getEstoqueCanaisSobEncomenda() {
        return estoqueCanaisSobEncomenda;
    }

    public void setEstoqueCanaisSobEncomenda(int estoqueCanaisSobEncomenda) {
        this.estoqueCanaisSobEncomenda = estoqueCanaisSobEncomenda;
    }

    public String getEmpresaRazaoSocial() {
        return empresaRazaoSocial;
    }

    public String getEmpresaCnpj() {
        return empresaCnpj;
    }

    public String getEmpresaEmail() {
        return empresaEmail;
    }

    public String getEmpresaWhatsapp() {
        return empresaWhatsapp;
    }

    public String getEmpresaEndereco() {
        return empresaEndereco;
    }

    /** Valores já validados e normalizados (CNPJ e WhatsApp só com letras/números). */
    public void definirEmpresa(String razaoSocial, String cnpj, String email, String whatsapp, String endereco) {
        this.empresaRazaoSocial = razaoSocial;
        this.empresaCnpj = cnpj;
        this.empresaEmail = email;
        this.empresaWhatsapp = whatsapp;
        this.empresaEndereco = endereco;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
