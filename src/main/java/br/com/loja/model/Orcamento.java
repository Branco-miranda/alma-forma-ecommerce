package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

/** Orçamento enviado ao cliente de uma encomenda (colunas orcamento_* da tabela encomendas). */
@Embeddable
public class Orcamento {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    @Column(name = "orcamento_valor_total", precision = 12, scale = 2)
    private BigDecimal valorTotal;

    @Column(name = "orcamento_percentual_sinal", precision = 5, scale = 2)
    private BigDecimal percentualSinal;

    @Column(name = "orcamento_prazo_dias")
    private Integer prazoDias;

    @Column(name = "orcamento_valido_ate")
    private LocalDate validoAte;

    @Column(name = "orcamento_observacao", columnDefinition = "text")
    private String observacao;

    @Column(name = "orcamento_em")
    private Instant orcadoEm;

    /** Exigido pelo JPA. */
    protected Orcamento() {
    }

    public Orcamento(BigDecimal valorTotal, BigDecimal percentualSinal, int prazoDias, LocalDate validoAte,
                     String observacao) {
        this.valorTotal = valorTotal;
        this.percentualSinal = percentualSinal;
        this.prazoDias = prazoDias;
        this.validoAte = validoAte;
        this.observacao = observacao;
        this.orcadoEm = Instant.now();
    }

    /** Valor do sinal em reais: valor total × % do sinal, arredondado para centavos. */
    public BigDecimal getValorSinal() {
        return valorTotal.multiply(percentualSinal).divide(CEM, 2, RoundingMode.HALF_UP);
    }

    /** O orçamento vale até o fim do dia de validade (inclusive). */
    public boolean isVencidoEm(LocalDate hoje) {
        return hoje.isAfter(validoAte);
    }

    public BigDecimal getValorTotal() {
        return valorTotal;
    }

    public BigDecimal getPercentualSinal() {
        return percentualSinal;
    }

    public Integer getPrazoDias() {
        return prazoDias;
    }

    public LocalDate getValidoAte() {
        return validoAte;
    }

    public String getObservacao() {
        return observacao;
    }

    public Instant getOrcadoEm() {
        return orcadoEm;
    }
}
