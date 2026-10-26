package br.com.loja.notificacao;

import br.com.loja.model.StatusEncomenda;

/**
 * Avisos enviados a cliente e admin sobre encomendas. Hoje a única implementação só registra em
 * log ({@link NotificadorLog}); o envio real de e-mail será outra implementação desta interface.
 *
 * <p>Os services chamam o notificador só depois do commit da transação, para nunca avisar sobre
 * algo que acabou não sendo gravado.
 */
public interface Notificador {

    /** Encomenda nova: confirmação para o cliente (com o link de acompanhamento) e aviso para o admin. */
    void encomendaRecebida(EncomendaNotificada encomenda);

    /** Orçamento pronto: o cliente pode aprovar ou recusar pelo link. */
    void orcamentoEnviado(EncomendaNotificada encomenda);

    /** Qualquer outra mudança de status. */
    void statusAlterado(EncomendaNotificada encomenda, StatusEncomenda novoStatus);

    /**
     * Dados copiados da encomenda (e não a entidade), porque o aviso acontece depois do fim da
     * transação.
     */
    record EncomendaNotificada(Long id, String token, String clienteNome, String clienteEmail) {
    }
}
