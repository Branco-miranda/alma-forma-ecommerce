package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/**
 * Estimativa interna de custo de uma encomenda (colunas estimativa_* da tabela encomendas).
 * Os filamentos e gramas ficam em {@link FilamentoEstimado}. Nunca vai para o cliente.
 */
@Embeddable
public class EstimativaCusto {

    @Column(name = "estimativa_tempo_impressao_min")
    private Integer tempoImpressaoMin;

    @Column(name = "estimativa_tempo_montagem_min")
    private Integer tempoMontagemMin;

    @Column(name = "estimativa_custo_embalagem", precision = 12, scale = 2)
    private BigDecimal custoEmbalagem;

    @Column(name = "estimativa_custo_componentes", precision = 12, scale = 2)
    private BigDecimal custoComponentes;

    /** Exigido pelo JPA. */
    protected EstimativaCusto() {
    }

    public EstimativaCusto(int tempoImpressaoMin, int tempoMontagemMin, BigDecimal custoEmbalagem,
                           BigDecimal custoComponentes) {
        this.tempoImpressaoMin = tempoImpressaoMin;
        this.tempoMontagemMin = tempoMontagemMin;
        this.custoEmbalagem = custoEmbalagem;
        this.custoComponentes = custoComponentes;
    }

    public Integer getTempoImpressaoMin() {
        return tempoImpressaoMin;
    }

    public Integer getTempoMontagemMin() {
        return tempoMontagemMin;
    }

    public BigDecimal getCustoEmbalagem() {
        return custoEmbalagem;
    }

    public BigDecimal getCustoComponentes() {
        return custoComponentes;
    }
}
