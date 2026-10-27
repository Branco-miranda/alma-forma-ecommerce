package br.com.loja.service;

import br.com.loja.dto.AlertaCobrancaResposta;
import br.com.loja.dto.CobrancaAdminResposta;
import br.com.loja.dto.PagamentoPublicoResposta;
import br.com.loja.model.Cobranca;
import br.com.loja.model.Encomenda;
import br.com.loja.model.Pedido;
import br.com.loja.model.StatusCobranca;
import br.com.loja.model.StatusEncomenda;
import br.com.loja.model.StatusPedido;
import br.com.loja.pagamento.GatewayPagamento;
import br.com.loja.repository.CobrancaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Cobranças nas respostas da API. Os alertas do admin são calculados aqui, a partir do status da
 * cobrança e do pedido (ou da encomenda), para sumirem sozinhos quando o problema é resolvido.
 */
@Component
public class CobrancaMapeador {

    static final String ALERTA_DIVERGENTE = "O valor aprovado no Mercado Pago é diferente do cobrado: nada foi liberado. "
            + "Confira no painel do Mercado Pago e reembolse se for o caso.";
    static final String ALERTA_CONTESTADA = "O cliente abriu uma contestação (chargeback ou mediação) no Mercado Pago.";
    static final String ALERTA_CANCELADO = "Pagamento aprovado, mas o pedido está cancelado (ex.: pago depois do prazo): "
            + "reembolse no Mercado Pago e registre aqui, ou fale com o cliente.";
    static final String ALERTA_DUPLICADO = "Pagamento em duplicidade: reembolse este no Mercado Pago e registre aqui.";

    private final CobrancaRepository repository;
    private final GatewayPagamento gateway;

    public CobrancaMapeador(CobrancaRepository repository, GatewayPagamento gateway) {
        this.repository = repository;
        this.gateway = gateway;
    }

    /** O botão "Pagar" aparece: pedido aguardando, dentro do prazo, sem pagamento já confirmado ou em análise. */
    public boolean podePagarPedido(Pedido p) {
        return p.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO && p.getPagarAte() != null
                && p.getPagarAte().isAfter(Instant.now()) && podeAbrirOutra(repository.findByPedidoIdOrderByIdAsc(p.getId()));
    }

    public boolean podePagarSinal(Encomenda e) {
        return e.getStatus() == StatusEncomenda.AGUARDANDO_SINAL && e.getOrcamento().isPresent()
                && podeAbrirOutra(repository.findByEncomendaIdOrderByIdAsc(e.getId()));
    }

    private boolean podeAbrirOutra(List<Cobranca> cobrancas) {
        return gateway.configurado() && cobrancas.stream()
                .noneMatch(c -> c.getStatus().isConfirmada() || c.getStatus() == StatusCobranca.EM_ANALISE);
    }

    public List<CobrancaAdminResposta> doPedido(Pedido p) {
        return paraAdmin(repository.findByPedidoIdOrderByIdAsc(p.getId()), p.getStatus() == StatusPedido.CANCELADO);
    }

    public List<CobrancaAdminResposta> daEncomenda(Encomenda e) {
        boolean encerrada = e.getStatus() == StatusEncomenda.CANCELADA || e.getStatus() == StatusEncomenda.RECUSADA;
        return paraAdmin(repository.findByEncomendaIdOrderByIdAsc(e.getId()), encerrada);
    }

    /** Última tentativa, só enquanto o pedido aguarda pagamento. */
    public PagamentoPublicoResposta publicoDoPedido(Pedido p) {
        return p.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO
                ? ultima(repository.findByPedidoIdOrderByIdAsc(p.getId())) : null;
    }

    /** Última tentativa, só enquanto a encomenda aguarda o sinal. */
    public PagamentoPublicoResposta publicoDaEncomenda(Encomenda e) {
        return e.getStatus() == StatusEncomenda.AGUARDANDO_SINAL
                ? ultima(repository.findByEncomendaIdOrderByIdAsc(e.getId())) : null;
    }

    /** Para o Início do painel. */
    @Transactional(readOnly = true)
    public List<AlertaCobrancaResposta> alertas() {
        return repository.comAlerta().stream().map(c -> {
            boolean encerrado = c.isDoPedido() ? c.getPedido().getStatus() == StatusPedido.CANCELADO
                    : c.getEncomenda().getStatus() == StatusEncomenda.CANCELADA
                    || c.getEncomenda().getStatus() == StatusEncomenda.RECUSADA;
            String alerta = switch (c.getStatus()) {
                case DIVERGENTE -> ALERTA_DIVERGENTE;
                case CONTESTADA -> ALERTA_CONTESTADA;
                default -> encerrado ? ALERTA_CANCELADO : ALERTA_DUPLICADO;
            };
            return new AlertaCobrancaResposta(c.getId(), c.isDoPedido() ? c.getPedido().getId() : null,
                    c.isDoPedido() ? null : c.getEncomenda().getId(), c.getStatus(), c.getValor(), alerta);
        }).toList();
    }

    private static PagamentoPublicoResposta ultima(List<Cobranca> cobrancas) {
        if (cobrancas.isEmpty()) {
            return null;
        }
        Cobranca c = cobrancas.getLast();
        // O cliente não precisa saber de divergência ou disputa: para ele, o pagamento está sendo conferido.
        StatusCobranca status = c.getStatus().isConfirmada() ? StatusCobranca.EM_ANALISE : c.getStatus();
        return new PagamentoPublicoResposta(c.getMetodo(), status);
    }

    private static List<CobrancaAdminResposta> paraAdmin(List<Cobranca> cobrancas, boolean alvoEncerrado) {
        List<CobrancaAdminResposta> respostas = new ArrayList<>();
        boolean jaHaviaAprovada = false;
        for (Cobranca c : cobrancas) {
            String alerta = switch (c.getStatus()) {
                case DIVERGENTE -> ALERTA_DIVERGENTE;
                case CONTESTADA -> ALERTA_CONTESTADA;
                case APROVADA -> alvoEncerrado ? ALERTA_CANCELADO : jaHaviaAprovada ? ALERTA_DUPLICADO : null;
                default -> null;
            };
            if (c.getStatus() == StatusCobranca.APROVADA) {
                jaHaviaAprovada = true;
            }
            CobrancaAdminResposta.Reembolso reembolso = c.isReembolsoRegistrado()
                    ? new CobrancaAdminResposta.Reembolso(c.getReembolsoValor(), c.getReembolsoObservacao(),
                    c.getReembolsadoPor(), c.getReembolsadoEm())
                    : null;
            respostas.add(new CobrancaAdminResposta(c.getId(), c.getMetodo(), c.getValor(), c.getStatus(),
                    c.getStatusDetalhe(), c.getPagamentoId(), c.getCheckoutId(), c.getPagarAte(), c.getAprovadoEm(),
                    reembolso, alerta, podeRegistrarReembolso(c), c.getCriadoEm(), c.getAtualizadoEm()));
        }
        return respostas;
    }

    static boolean podeRegistrarReembolso(Cobranca c) {
        return c.getStatus().isConfirmada() && !c.isReembolsoRegistrado();
    }
}
