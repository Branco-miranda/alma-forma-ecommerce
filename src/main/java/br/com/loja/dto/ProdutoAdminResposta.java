package br.com.loja.dto;

import br.com.loja.model.Canal;
import br.com.loja.model.CustoProducao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.Margem;
import br.com.loja.model.MargemCanal;
import br.com.loja.model.OrigemModelo;
import br.com.loja.model.StatusProduto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Produto como o admin vê: inclui custo por variante, margem, estoque e dados internos.
 *
 * @param tempoImpressaoMin tempo de impressão de uma unidade (todas as peças)
 * @param precosCanal       preço em cada canal (site = preço de venda), com a comissão e a taxa do canal
 * @param avisos            alertas que não impedem a operação (ex.: peça maior que a impressora)
 */
public record ProdutoAdminResposta(
        Long id,
        String nome,
        String slug,
        String descricao,
        BigDecimal precoVenda,
        StatusProduto status,
        Disponibilidade disponibilidade,
        Integer prazoProducaoDias,
        String observacoesPreparo,
        int tempoMontagemMin,
        BigDecimal custoEmbalagem,
        Integer pesoEmbaladoGramas,
        BigDecimal embalagemComprimentoCm,
        BigDecimal embalagemLarguraCm,
        BigDecimal embalagemAlturaCm,
        OrigemModelo origemModelo,
        String tipoLicenca,
        String linkModelo,
        String creditoAutor,
        int tempoImpressaoMin,
        List<PecaResposta> pecas,
        List<ComponenteResposta> componentes,
        List<VarianteResposta> variantes,
        List<PrecoCanalResposta> precosCanal,
        List<ImagemResposta> imagens,
        Instant criadoEm,
        Instant atualizadoEm,
        List<String> avisos
) {

    /** @param cabeNaImpressora false se alguma dimensão passa do volume de impressão configurado */
    public record PecaResposta(Long id, String nome, int quantidade, int tempoImpressaoMin, BigDecimal gramas,
                               BigDecimal larguraMm, BigDecimal profundidadeMm, BigDecimal alturaMm,
                               boolean cabeNaImpressora) {
    }

    public record ComponenteResposta(Long id, String nome, BigDecimal quantidade, BigDecimal custoUnitario,
                                     BigDecimal custoTotal) {
    }

    /**
     * @param margem preço de venda do produto - custo total desta variante (sem comissão nem imposto)
     * @param canais margem real em cada canal com preço (depois de comissão, taxa fixa e imposto)
     */
    public record VarianteResposta(Long id, String nome, String sku, int estoque,
                                   List<FilamentoDaPecaResposta> filamentos, CustoProducao custo, Margem margem,
                                   List<MargemCanal> canais) {
    }

    /**
     * @param preco    null quando o marketplace não tem preço digitado e ainda não há variante para sugerir
     * @param digitado false quando vale o preço sugerido (o maior entre as variantes)
     */
    public record PrecoCanalResposta(Canal canal, String nome, BigDecimal preco, boolean digitado,
                                     BigDecimal comissaoPercentual, BigDecimal taxaFixa) {
    }

    public record FilamentoDaPecaResposta(Long pecaId, String peca, Long filamentoId, String filamento) {
    }
}
