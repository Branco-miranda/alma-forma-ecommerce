package br.com.loja.service;

import br.com.loja.dto.PedidoAdminResposta;
import br.com.loja.dto.PedidoPublicoResposta;
import br.com.loja.dto.PedidoResumoResposta;
import br.com.loja.model.Endereco;
import br.com.loja.model.ItemPedido;
import br.com.loja.model.Pedido;
import org.springframework.stereotype.Component;

/**
 * Converte pedidos em respostas da API. A resposta pública é montada campo a campo, de propósito:
 * nada de contato, rua e número, reserva de estoque ou autor das mudanças.
 */
@Component
public class PedidoMapeador {

    private final CobrancaMapeador cobrancaMapeador;

    public PedidoMapeador(CobrancaMapeador cobrancaMapeador) {
        this.cobrancaMapeador = cobrancaMapeador;
    }

    public PedidoPublicoResposta paraPublico(Pedido p) {
        return new PedidoPublicoResposta(p.getStatus(),
                p.getItens().stream().map(i -> new PedidoPublicoResposta.Item(i.getProdutoNome(), i.getVarianteNome(),
                        i.getQuantidade(), i.getPrecoUnitario(), i.getSubtotal(), i.getDisponibilidade())).toList(),
                p.getSubtotal(), p.getFreteValor(), p.getFreteServico(), p.isFreteGratis(), p.getTotal(),
                p.getPrazoProducaoDias(), p.getFretePrazoDias(),
                p.getDataEstimadaEntrega(), p.getPagarAte(), p.getCodigoRastreio(), cobrancaMapeador.podePagarPedido(p),
                cobrancaMapeador.publicoDoPedido(p), p.getEndereco().getCidade(),
                p.getEndereco().getUf(),
                p.getHistorico().stream().map(h -> new PedidoPublicoResposta.Etapa(h.getStatus(), h.getCriadoEm())).toList(),
                p.getCriadoEm());
    }

    public PedidoAdminResposta paraAdmin(Pedido p) {
        Endereco e = p.getEndereco();
        return new PedidoAdminResposta(p.getId(), p.getToken(), "/pedido.html?token=" + p.getToken(), p.getStatus(),
                p.getStatus().proximosPermitidos(),
                new PedidoAdminResposta.Cliente(p.getClienteNome(), p.getClienteEmail(), p.getClienteWhatsapp()),
                new PedidoAdminResposta.Endereco(e.getCep(), e.getLogradouro(), e.getNumero(), e.getComplemento(),
                        e.getBairro(), e.getCidade(), e.getUf()),
                p.getItens().stream().map(PedidoMapeador::paraItemAdmin).toList(),
                p.getSubtotal(), p.getFreteValor(), p.getFretePrazoDias(), frete(p), p.getPrazoProducaoDias(), p.getTotal(),
                p.getDataEstimadaEntrega(), p.getPagarAte(), p.getCodigoRastreio(), cobrancaMapeador.doPedido(p),
                p.getHistorico().stream().map(h -> new PedidoAdminResposta.Historico(h.getStatus(), h.getAutor(),
                        h.getObservacao(), h.getCriadoEm())).toList(),
                p.getCriadoEm(), p.getAtualizadoEm());
    }

    public PedidoResumoResposta paraResumo(Pedido p) {
        int quantidade = p.getItens().stream().mapToInt(ItemPedido::getQuantidade).sum();
        return new PedidoResumoResposta(p.getId(), p.getStatus(), p.getClienteNome(), quantidade, p.getTotal(),
                p.getPagarAte(), p.getCriadoEm());
    }

    private static PedidoAdminResposta.Frete frete(Pedido p) {
        PedidoAdminResposta.Pacote pacote = p.getPacotePesoGramas() == null ? null
                : new PedidoAdminResposta.Pacote(p.getPacotePesoGramas(), p.getPacoteComprimentoCm(),
                p.getPacoteLarguraCm(), p.getPacoteAlturaCm());
        return new PedidoAdminResposta.Frete(p.getFreteServico(), p.getFreteCodigo(), p.getFreteOrigem(),
                p.isFreteGratis(), pacote);
    }

    private static PedidoAdminResposta.Item paraItemAdmin(ItemPedido i) {
        return new PedidoAdminResposta.Item(i.getVariante() == null ? null : i.getVariante().getId(), i.getSku(),
                i.getProdutoNome(), i.getVarianteNome(), i.getDisponibilidade(), i.getPrazoProducaoDias(),
                i.getQuantidade(), i.getPrecoUnitario(), i.getSubtotal(), i.getEstoqueReservado());
    }
}
