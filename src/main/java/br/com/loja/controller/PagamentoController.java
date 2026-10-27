package br.com.loja.controller;

import br.com.loja.dto.AlertaCobrancaResposta;
import br.com.loja.dto.ConferenciaPagamentoRequisicao;
import br.com.loja.dto.EncomendaPublicaResposta;
import br.com.loja.dto.PagamentoIniciadoResposta;
import br.com.loja.dto.PagamentoRequisicao;
import br.com.loja.dto.PedidoPublicoResposta;
import br.com.loja.dto.ReembolsoRequisicao;
import br.com.loja.pagamento.GatewayPagamento.NotificacaoRecebida;
import br.com.loja.service.CobrancaMapeador;
import br.com.loja.service.PagamentoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pagamento online. O cliente (pelo token do link) abre a página do gateway e confere o pagamento ao
 * voltar; o gateway avisa pelo webhook; o admin registra reembolsos.
 */
@RestController
public class PagamentoController {

    private final PagamentoService service;
    private final CobrancaMapeador cobrancaMapeador;

    public PagamentoController(PagamentoService service, CobrancaMapeador cobrancaMapeador) {
        this.service = service;
        this.cobrancaMapeador = cobrancaMapeador;
    }

    /** Abre (ou reaproveita) a página de pagamento do pedido no método escolhido. 409 se não dá mais para pagar. */
    @PostMapping("/api/pedidos/{token}/pagamento")
    public PagamentoIniciadoResposta pagarPedido(@PathVariable String token, @Valid @RequestBody PagamentoRequisicao r) {
        return service.pagarPedido(token, r.metodo());
    }

    @PostMapping("/api/encomendas/{token}/pagamento")
    public PagamentoIniciadoResposta pagarSinal(@PathVariable String token, @Valid @RequestBody PagamentoRequisicao r) {
        return service.pagarSinal(token, r.metodo());
    }

    /** Volta do gateway ou "Já paguei": consulta o pagamento na API do gateway e devolve o pedido atualizado. */
    @PostMapping("/api/pedidos/{token}/pagamento/conferir")
    public PedidoPublicoResposta conferirPedido(@PathVariable String token,
                                                @Valid @RequestBody(required = false) ConferenciaPagamentoRequisicao r,
                                                HttpServletRequest request) {
        return service.conferirPedido(token, r == null ? null : r.pagamentoId(), request.getRemoteAddr());
    }

    @PostMapping("/api/encomendas/{token}/pagamento/conferir")
    public EncomendaPublicaResposta conferirSinal(@PathVariable String token,
                                                  @Valid @RequestBody(required = false) ConferenciaPagamentoRequisicao r,
                                                  HttpServletRequest request) {
        return service.conferirSinal(token, r == null ? null : r.pagamentoId(), request.getRemoteAddr());
    }

    /**
     * Webhook do gateway (sem login e sem CSRF: quem chama é o gateway). 200 depois de aplicar (ou se o aviso
     * não interessa), 401 se a assinatura não confere e 503 se a API do gateway não respondeu (ele reenvia).
     */
    @PostMapping("/api/pagamentos/webhook")
    public void webhook(@RequestBody(required = false) String corpo, HttpServletRequest request) {
        Map<String, String> cabecalhos = new HashMap<>();
        for (String nome : Collections.list(request.getHeaderNames())) {
            cabecalhos.put(nome.toLowerCase(Locale.ROOT), request.getHeader(nome));
        }
        Map<String, String> parametros = new HashMap<>();
        request.getParameterMap().forEach((nome, valores) -> parametros.put(nome, valores.length > 0 ? valores[0] : null));
        service.receberNotificacao(new NotificacaoRecebida(cabecalhos, parametros, corpo));
    }

    /** Pagamentos que pedem ação (pago com pedido cancelado, duplicado, valor divergente, contestação). */
    @GetMapping("/api/admin/cobrancas/alertas")
    public List<AlertaCobrancaResposta> alertas() {
        return cobrancaMapeador.alertas();
    }

    /** Registra um reembolso feito no painel do gateway. Não muda o status do pedido. */
    @PostMapping("/api/admin/cobrancas/{id}/reembolso")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrarReembolso(@PathVariable Long id, @Valid @RequestBody ReembolsoRequisicao r, Principal admin) {
        service.registrarReembolso(id, r, admin.getName());
    }
}
