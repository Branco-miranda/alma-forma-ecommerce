package br.com.loja.service;

import br.com.loja.dto.PaginaResposta;
import br.com.loja.dto.PedidoAdminResposta;
import br.com.loja.dto.PedidoPublicoResposta;
import br.com.loja.dto.PedidoResumoResposta;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.EtapaFunil;
import br.com.loja.model.ItemPedido;
import br.com.loja.model.Pedido;
import br.com.loja.model.StatusPedido;
import br.com.loja.repository.PedidoRepository;
import br.com.loja.repository.VarianteRepository;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import br.com.loja.service.excecao.TransicaoInvalidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Pedidos depois de criados: acompanhamento público, gestão pelo admin e expiração dos não pagos.
 * Toda mudança de status trava a linha do pedido e passa por {@link #transicionar}.
 */
@Service
public class PedidoService {

    private static final Logger log = LoggerFactory.getLogger(PedidoService.class);
    private static final int TAMANHO_PAGINA_MAXIMO = 100;

    private final PedidoRepository repository;
    private final VarianteRepository varianteRepository;
    private final FilaProducaoService filaService;
    private final FunilService funilService;
    private final PedidoMapeador mapeador;
    private final CobrancaService cobrancaService;
    private final TransactionTemplate transacao;

    public PedidoService(PedidoRepository repository, VarianteRepository varianteRepository,
                         FilaProducaoService filaService, FunilService funilService, PedidoMapeador mapeador,
                         CobrancaService cobrancaService, PlatformTransactionManager gerenciador) {
        this.repository = repository;
        this.varianteRepository = varianteRepository;
        this.filaService = filaService;
        this.funilService = funilService;
        this.mapeador = mapeador;
        this.cobrancaService = cobrancaService;
        this.transacao = new TransactionTemplate(gerenciador);
    }

    // ===================== Público =====================

    @Transactional(readOnly = true)
    public PedidoPublicoResposta buscarPublico(String token) {
        return repository.findByToken(token).map(mapeador::paraPublico)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não encontrado."));
    }

    // ===================== Admin =====================

    /** @param status vazio lista todos; @param busca procura no nome e no e-mail do cliente */
    @Transactional(readOnly = true)
    public PaginaResposta<PedidoResumoResposta> listar(List<StatusPedido> status, String busca, int pagina, int tamanho) {
        Pageable pageable = PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanho, 1, TAMANHO_PAGINA_MAXIMO),
                Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.desc("id")));
        List<StatusPedido> filtro = status == null || status.isEmpty() ? List.copyOf(EnumSet.allOf(StatusPedido.class)) : status;
        String termo = ProdutoService.limpar(busca);
        String padrao = termo == null ? "%"
                : "%" + termo.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return PaginaResposta.de(repository.buscarParaPainel(filtro, padrao, pageable).map(mapeador::paraResumo));
    }

    @Transactional(readOnly = true)
    public PedidoAdminResposta buscarAdmin(Long id) {
        return mapeador.paraAdmin(buscarEntidade(id));
    }

    @Transactional
    public PedidoAdminResposta mudarStatus(Long id, StatusPedido novo, String observacao, String autor) {
        Pedido pedido = buscarComTrava(id);
        transicionar(pedido, novo, autor, ProdutoService.limpar(observacao));
        repository.flush();
        return mapeador.paraAdmin(pedido);
    }

    @Transactional
    public PedidoAdminResposta informarRastreio(Long id, String codigo) {
        Pedido pedido = buscarComTrava(id);
        if (pedido.getStatus() == StatusPedido.CANCELADO) {
            throw new RegraDeNegocioException("O pedido está cancelado.");
        }
        pedido.setCodigoRastreio(codigo.trim());
        repository.flush();
        return mapeador.paraAdmin(pedido);
    }

    /** Ajusta o frete de um pedido ainda não pago: recalcula total e data estimada. */
    @Transactional
    public PedidoAdminResposta ajustarFrete(Long id, BigDecimal valor, int prazoDias) {
        Pedido pedido = buscarComTrava(id);
        if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO) {
            throw new RegraDeNegocioException("O frete só pode ser ajustado antes do pagamento.");
        }
        pedido.marcarFreteManual();
        // A página de pagamento aberta cobra o total antigo: o cliente abre outra com o valor novo.
        cobrancaService.cancelarAbertasDoPedido(pedido.getId(), "O valor do frete mudou.");
        pedido.definirEntrega(valor, prazoDias, pedido.getPrazoProducaoDias(),
                DiasUteis.somar(EncomendaService.hoje(), pedido.getPrazoProducaoDias() + prazoDias));
        repository.flush();
        return mapeador.paraAdmin(pedido);
    }

    // ===================== Pagamento =====================

    /** Pagamento aprovado no gateway (já conferido pelo PagamentoService, com o pedido travado). */
    void confirmarPagamento(Pedido pedido, String observacao) {
        transicionar(pedido, StatusPedido.PAGO, Pedido.AUTOR_SISTEMA, observacao);
    }

    // ===================== Expiração =====================

    /**
     * Cancela os pedidos não pagos cujo prazo venceu, devolvendo o estoque reservado. Cada pedido em
     * sua própria transação: um erro em um não impede os outros.
     *
     * @return quantos pedidos foram cancelados
     */
    public int expirarVencidos() {
        int cancelados = 0;
        for (Long id : repository.idsVencidos(Instant.now())) {
            try {
                Boolean cancelou = transacao.execute(status -> expirar(id));
                if (Boolean.TRUE.equals(cancelou)) {
                    cancelados++;
                }
            } catch (RuntimeException e) {
                log.error("Não foi possível expirar o pedido #{}", id, e);
            }
        }
        return cancelados;
    }

    private boolean expirar(Long id) {
        Pedido pedido = buscarComTrava(id);
        // Conferido de novo com a linha travada: o admin pode ter marcado como pago neste meio-tempo.
        if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO || pedido.getPagarAte() == null
                || pedido.getPagarAte().isAfter(Instant.now())) {
            return false;
        }
        transicionar(pedido, StatusPedido.CANCELADO, Pedido.AUTOR_SISTEMA, "Prazo para pagamento venceu.");
        return true;
    }

    // ===================== Transições =====================

    /**
     * Valida e aplica a mudança de status, com os efeitos:
     * <ul>
     *   <li>PAGO: itens sob encomenda entram na fila de produção (origem PEDIDO) e as outras páginas de
     *       pagamento em aberto são canceladas (evita pagamento em dobro);</li>
     *   <li>CANCELADO: o estoque reservado volta, os itens saem da fila e as páginas de pagamento são canceladas;</li>
     *   <li>PRONTO_PARA_ENVIO: os itens saem da fila (já foram produzidos).</li>
     * </ul>
     */
    private void transicionar(Pedido pedido, StatusPedido novo, String autor, String observacao) {
        StatusPedido atual = pedido.getStatus();
        if (!pedido.mudarStatus(novo, autor, observacao)) {
            throw new TransicaoInvalidaException("Não é possível passar de " + atual + " para " + novo + ".");
        }
        switch (novo) {
            case PAGO -> {
                for (ItemPedido item : pedido.getItens()) {
                    if (item.getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA && item.getVariante() != null) {
                        filaService.adicionarDoPedido(pedido, item.getVariante(), item.getQuantidade());
                    }
                }
                cobrancaService.cancelarAbertasDoPedido(pedido.getId(), "O pedido já foi pago.");
                Transacoes.aposCommit(() -> funilService.registrar(EtapaFunil.PEDIDO_PAGO));
            }
            case CANCELADO -> {
                for (ItemPedido item : pedido.getItens()) {
                    if (item.getEstoqueReservado() > 0 && item.getVariante() != null) {
                        varianteRepository.devolver(item.getVariante().getId(), item.getEstoqueReservado());
                        item.zerarReserva();
                    }
                }
                filaService.removerDoPedido(pedido.getId());
                cobrancaService.cancelarAbertasDoPedido(pedido.getId(), "Pedido cancelado.");
            }
            case PRONTO_PARA_ENVIO -> filaService.removerDoPedido(pedido.getId());
            default -> {
                // sem efeito extra
            }
        }
    }

    // ===================== Apoio =====================

    private Pedido buscarEntidade(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido " + id + " não encontrado."));
    }

    private Pedido buscarComTrava(Long id) {
        return repository.buscarComTrava(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido " + id + " não encontrado."));
    }
}
