package br.com.loja.service;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Mantém os arquivos de imagem em sintonia com o banco. Arquivos não participam da transação,
 * então agendamos o que fazer com eles conforme o resultado dela:
 * <ul>
 *   <li>apagar arquivo: só depois do commit (se o banco falhar, a imagem continua válida);</li>
 *   <li>arquivo recém-gravado: apagar se a transação for desfeita (para não sobrar lixo).</li>
 * </ul>
 */
final class Transacoes {

    private Transacoes() {
    }

    static void aposCommit(Runnable acao) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                acao.run();
            }
        });
    }

    static void seForDesfeita(Runnable acao) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    acao.run();
                }
            }
        });
    }
}
