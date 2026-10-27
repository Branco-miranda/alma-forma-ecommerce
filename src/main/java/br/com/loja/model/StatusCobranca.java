package br.com.loja.model;

/**
 * Situação de uma cobrança, traduzida do status do gateway.
 * <ul>
 *   <li>PENDENTE: página aberta ou Pix gerado, ainda sem pagamento;</li>
 *   <li>EM_ANALISE: o gateway está analisando o pagamento (ex.: cartão em revisão);</li>
 *   <li>APROVADA: pago e conferido (valor igual ao cobrado);</li>
 *   <li>RECUSADA, EXPIRADA, CANCELADA: não pagou; o cliente pode tentar de novo enquanto o pedido aguardar;</li>
 *   <li>DIVERGENTE: o gateway aprovou um valor diferente do cobrado; nada é liberado e o admin é alertado;</li>
 *   <li>REEMBOLSADA, CONTESTADA: depois de aprovada, o dinheiro voltou ou o cliente abriu disputa.</li>
 * </ul>
 */
public enum StatusCobranca {

    PENDENTE,
    EM_ANALISE,
    APROVADA,
    RECUSADA,
    EXPIRADA,
    CANCELADA,
    DIVERGENTE,
    REEMBOLSADA,
    CONTESTADA;

    /** A página de pagamento ainda pode receber o pagamento (o cartão recusado pode ser tentado de novo nela). */
    public boolean isEmAberto() {
        return this == PENDENTE || this == EM_ANALISE || this == RECUSADA;
    }

    /** O gateway já confirmou dinheiro nesta cobrança (mesmo que depois tenha voltado). */
    public boolean isConfirmada() {
        return this == APROVADA || this == DIVERGENTE || this == REEMBOLSADA || this == CONTESTADA;
    }
}
