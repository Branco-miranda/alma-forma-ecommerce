package br.com.loja.service;

import br.com.loja.model.Cobranca;
import br.com.loja.pagamento.GatewayPagamento;
import br.com.loja.repository.CobrancaRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Cancela as páginas de pagamento que não devem mais ser usadas (pedido cancelado, valor mudou, cliente
 * trocou de método). Fica separado do PagamentoService para pedidos e encomendas poderem usá-lo sem
 * dependência circular.
 */
@Service
public class CobrancaService {

    private final CobrancaRepository repository;
    private final GatewayPagamento gateway;

    public CobrancaService(CobrancaRepository repository, GatewayPagamento gateway) {
        this.repository = repository;
        this.gateway = gateway;
    }

    /** Chamar dentro da transação que mudou o pedido. */
    void cancelarAbertasDoPedido(Long pedidoId, String motivo) {
        cancelarAbertas(repository.findByPedidoIdOrderByIdAsc(pedidoId), motivo);
    }

    /** Chamar dentro da transação que mudou a encomenda. */
    void cancelarAbertasDaEncomenda(Long encomendaId, String motivo) {
        cancelarAbertas(repository.findByEncomendaIdOrderByIdAsc(encomendaId), motivo);
    }

    /**
     * Marca como canceladas as cobranças ainda em aberto e, depois do commit, pede ao gateway para
     * encerrar as páginas (se o cliente pagar mesmo assim, a notificação é registrada e o admin, alertado).
     */
    void cancelarAbertas(List<Cobranca> cobrancas, String motivo) {
        List<String> paginas = new ArrayList<>();
        for (Cobranca c : cobrancas) {
            if (c.getStatus().isEmAberto()) {
                c.cancelar(motivo);
                if (c.getCheckoutId() != null) {
                    paginas.add(c.getCheckoutId());
                }
            }
        }
        if (!paginas.isEmpty()) {
            Transacoes.aposCommit(() -> paginas.forEach(gateway::encerrarCheckout));
        }
    }
}
