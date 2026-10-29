package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Comissão e taxa de um canal de venda (migração V11). Uma linha por canal. A comissão do site
 * (taxa do Mercado Pago) é a que entra no preço sugerido dos produtos e das encomendas.
 */
@Entity
@Table(name = "canais_venda")
public class CanalVenda {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Canal canal;

    /** % sobre o preço de venda (10.00 = 10%). */
    @Column(name = "comissao_percentual", nullable = false, precision = 5, scale = 2)
    private BigDecimal comissaoPercentual;

    /** Cobrada por unidade vendida. */
    @Column(name = "taxa_fixa", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxaFixa;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Exigido pelo JPA. */
    protected CanalVenda() {
    }

    /** Para testes de unidade; no banco, as linhas vêm da migração V11. */
    public CanalVenda(Canal canal, BigDecimal comissaoPercentual, BigDecimal taxaFixa) {
        this.canal = canal;
        this.comissaoPercentual = comissaoPercentual;
        this.taxaFixa = taxaFixa;
        this.atualizadoEm = Instant.now();
    }

    @PreUpdate
    void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    public Canal getCanal() {
        return canal;
    }

    public BigDecimal getComissaoPercentual() {
        return comissaoPercentual;
    }

    public BigDecimal getTaxaFixa() {
        return taxaFixa;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public void alterar(BigDecimal comissaoPercentual, BigDecimal taxaFixa) {
        this.comissaoPercentual = comissaoPercentual;
        this.taxaFixa = taxaFixa;
    }
}
