package br.com.loja.controller;

import br.com.loja.cep.ConsultaCep;
import br.com.loja.dto.CotacaoFreteRequisicao;
import br.com.loja.dto.CotacaoFreteResposta;
import br.com.loja.dto.PedidoCriadoResposta;
import br.com.loja.dto.PedidoPublicoResposta;
import br.com.loja.dto.PedidoRequisicao;
import br.com.loja.dto.ResumoCheckoutRequisicao;
import br.com.loja.dto.ResumoCheckoutResposta;
import br.com.loja.service.CheckoutService;
import br.com.loja.service.FreteService;
import br.com.loja.service.PagamentoService;
import br.com.loja.service.PedidoService;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas públicas do checkout (sem login; POSTs exigem o token CSRF): consulta de CEP, resumo,
 * cotação de frete, criação do pedido e acompanhamento pelo token.
 */
@RestController
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final PedidoService pedidoService;
    private final ConsultaCep consultaCep;
    private final FreteService freteService;
    private final PagamentoService pagamentoService;

    public CheckoutController(CheckoutService checkoutService, PedidoService pedidoService, ConsultaCep consultaCep,
                              FreteService freteService, PagamentoService pagamentoService) {
        this.checkoutService = checkoutService;
        this.pedidoService = pedidoService;
        this.consultaCep = consultaCep;
        this.freteService = freteService;
        this.pagamentoService = pagamentoService;
    }

    /** Cidade, estado e (quando houver) rua e bairro do CEP. 404 se não existe; 503 se o serviço não respondeu. */
    @GetMapping("/api/cep/{cep}")
    public ConsultaCep.EnderecoCep cep(@PathVariable String cep) {
        String digitos = cep.replaceAll("\\D", "");
        if (digitos.length() != 8) {
            throw new CampoInvalidoException("cep", "CEP inválido. Use 8 números.");
        }
        return consultaCep.consultar(digitos)
                .orElseThrow(() -> new RecursoNaoEncontradoException("CEP não encontrado. Confira os números."));
    }

    @PostMapping("/api/checkout/resumo")
    public ResumoCheckoutResposta resumo(@Valid @RequestBody ResumoCheckoutRequisicao requisicao) {
        return checkoutService.resumo(requisicao.itens());
    }

    /** Opções de frete (serviço, preço, prazo e data estimada). Se o Melhor Envio falhar, vem a tabela de reserva. */
    @PostMapping("/api/frete/cotar")
    public CotacaoFreteResposta cotarFrete(@Valid @RequestBody CotacaoFreteRequisicao requisicao) {
        return freteService.cotar(requisicao.cep(), requisicao.itens());
    }

    @PostMapping("/api/pedidos")
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoCriadoResposta criar(@Valid @RequestBody PedidoRequisicao requisicao, HttpServletRequest request) {
        // Primeiro o pedido (com a reserva) é gravado; só depois, fora da transação, a página de pagamento é aberta.
        PedidoCriadoResposta criado = checkoutService.criar(requisicao, request.getRemoteAddr());
        return pagamentoService.pagarAposCriar(criado, requisicao.metodoPagamento());
    }

    @GetMapping("/api/pedidos/{token}")
    public PedidoPublicoResposta acompanhar(@PathVariable String token) {
        return pedidoService.buscarPublico(token);
    }
}
