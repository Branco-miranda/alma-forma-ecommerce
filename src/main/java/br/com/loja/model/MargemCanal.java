package br.com.loja.model;

import java.math.BigDecimal;

/**
 * Margem real de uma variante num canal: o que sobra do preço depois da comissão, da taxa fixa, do
 * imposto e do custo. Calculada na hora, nunca gravada (ver CalculadoraDeCusto).
 *
 * @param preco         preço no canal (site: preço de venda; marketplaces: digitado ou sugerido)
 * @param precoDigitado false quando o marketplace não tem preço digitado e vale o sugerido
 * @param comissao      preço × % de comissão do canal
 * @param imposto       preço × % de imposto das configurações
 * @param recebido      preço - comissão - taxa fixa - imposto (o que fica para a loja antes do custo)
 * @param margem        recebido - custo, em R$ e em % do preço
 * @param precoSugerido (custo + taxa fixa) / (1 - margem alvo - imposto - comissão)
 */
public record MargemCanal(
        Canal canal,
        String nome,
        BigDecimal preco,
        boolean precoDigitado,
        BigDecimal comissao,
        BigDecimal taxaFixa,
        BigDecimal imposto,
        BigDecimal recebido,
        Margem margem,
        BigDecimal precoSugerido
) {
}
