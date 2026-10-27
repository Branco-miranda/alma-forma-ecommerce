package br.com.loja.pagamento;

import br.com.loja.model.MetodoPagamento;
import br.com.loja.model.StatusCobranca;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Gateway de pagamento com checkout hospedado: o cliente paga na página do gateway e a loja nunca
 * recebe dados de cartão. Trocar de gateway = escrever outra implementação desta interface.
 */
public interface GatewayPagamento {

    /** Credenciais presentes. Sem elas, o checkout cria o pedido e o pagamento fica para o admin combinar. */
    boolean configurado();

    /**
     * Abre a página de pagamento no gateway, já restrita ao método escolhido (Pix ou cartão, nunca boleto).
     *
     * @throws PagamentoIndisponivelException se o gateway não respondeu ou recusou a criação
     */
    Checkout criarCheckout(NovaCobranca cobranca);

    /** Faz a página parar de aceitar pagamentos. Melhor esforço: falhas só vão para o log. */
    void encerrarCheckout(String checkoutId);

    /**
     * Consulta o pagamento direto na API do gateway: é a única fonte em que a loja confia.
     *
     * @return vazio se o gateway não conhece esse pagamento
     * @throws PagamentoIndisponivelException se o gateway não respondeu
     */
    Optional<PagamentoConsultado> consultar(String pagamentoId);

    /**
     * Confere a assinatura de uma notificação (webhook) e devolve o ID do pagamento avisado.
     *
     * @return vazio se a notificação é autêntica, mas não é sobre um pagamento
     * @throws NotificacaoInvalidaException se a assinatura não confere (ou falta)
     */
    Optional<String> lerNotificacao(NotificacaoRecebida notificacao);

    /**
     * @param referencia     nossa referência da cobrança, devolvida pelo gateway em cada pagamento
     * @param descricao      texto do item na página de pagamento (sem dados pessoais)
     * @param emailPagador   pré-preenche o e-mail na página do gateway
     * @param expiraEm       depois disso a página não aceita mais pagamento
     * @param parcelasMaximas máximo de parcelas no cartão
     * @param urlRetorno     para onde o cliente volta depois de pagar (ou desistir)
     * @param urlNotificacao para onde o gateway manda os avisos (nulo = a configurada no painel do gateway)
     */
    record NovaCobranca(String referencia, MetodoPagamento metodo, BigDecimal valor, String descricao,
                        String emailPagador, Instant expiraEm, int parcelasMaximas, String urlRetorno,
                        String urlNotificacao) {
    }

    /** @param id ID da página no gateway; @param url para onde mandar o cliente */
    record Checkout(String id, String url) {
    }

    /**
     * @param referencia    a {@link NovaCobranca#referencia()} da cobrança a que o pagamento pertence
     * @param statusDetalhe motivo dado pelo gateway (ex.: cartão recusado por saldo)
     */
    record PagamentoConsultado(String id, String referencia, StatusCobranca status, String statusDetalhe,
                               BigDecimal valor, String moeda) {
    }

    /** O que chegou no webhook. Nomes de cabeçalho em minúsculas. */
    record NotificacaoRecebida(Map<String, String> cabecalhos, Map<String, String> parametros, String corpo) {
    }
}
