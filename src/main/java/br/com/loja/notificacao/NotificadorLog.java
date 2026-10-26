package br.com.loja.notificacao;

import br.com.loja.model.StatusEncomenda;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Implementação provisória: só registra no log o que seria enviado. O e-mail do cliente aparece
 * mascarado (ex.: "j***@gmail.com"), para não espalhar dado pessoal pelos logs; o token também
 * não é registrado, porque quem lê o log não deve conseguir abrir a encomenda.
 */
@Component
public class NotificadorLog implements Notificador {

    private static final Logger log = LoggerFactory.getLogger(NotificadorLog.class);

    @Override
    public void encomendaRecebida(EncomendaNotificada encomenda) {
        log.info("[notificação] Encomenda #{} recebida: confirmação para {} e aviso para o admin.",
                encomenda.id(), mascarar(encomenda.clienteEmail()));
    }

    @Override
    public void orcamentoEnviado(EncomendaNotificada encomenda) {
        log.info("[notificação] Encomenda #{}: orçamento enviado para {}.",
                encomenda.id(), mascarar(encomenda.clienteEmail()));
    }

    @Override
    public void statusAlterado(EncomendaNotificada encomenda, StatusEncomenda novoStatus) {
        log.info("[notificação] Encomenda #{}: status {} avisado para {}.",
                encomenda.id(), novoStatus, mascarar(encomenda.clienteEmail()));
    }

    static String mascarar(String email) {
        int arroba = email == null ? -1 : email.indexOf('@');
        if (arroba < 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(arroba);
    }
}
