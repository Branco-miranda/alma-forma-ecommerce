package br.com.loja.controller;

import br.com.loja.dto.FunilResposta;
import br.com.loja.dto.PaginaResposta;
import br.com.loja.dto.PedidoAcoesRequisicao;
import br.com.loja.dto.PedidoAdminResposta;
import br.com.loja.dto.PedidoResumoResposta;
import br.com.loja.model.StatusPedido;
import br.com.loja.service.FunilService;
import br.com.loja.service.PedidoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

/** Pedidos e funil no painel (exige login). */
@RestController
@RequestMapping("/api/admin")
public class PedidoAdminController {

    private final PedidoService pedidoService;
    private final FunilService funilService;

    public PedidoAdminController(PedidoService pedidoService, FunilService funilService) {
        this.pedidoService = pedidoService;
        this.funilService = funilService;
    }

    /** ?status=PAGO&status=EM_PRODUCAO filtra; ?busca= procura no nome e no e-mail do cliente. */
    @GetMapping("/pedidos")
    public PaginaResposta<PedidoResumoResposta> listar(@RequestParam(required = false) List<StatusPedido> status,
                                                      @RequestParam(required = false) String busca,
                                                      @RequestParam(defaultValue = "0") int pagina,
                                                      @RequestParam(defaultValue = "20") int tamanho) {
        return pedidoService.listar(status, busca, pagina, tamanho);
    }

    @GetMapping("/pedidos/{id}")
    public PedidoAdminResposta buscar(@PathVariable Long id) {
        return pedidoService.buscarAdmin(id);
    }

    /** Ex.: {"status": "PAGO"} marca como pago; {"status": "CANCELADO"} cancela e devolve o estoque. */
    @PostMapping("/pedidos/{id}/status")
    public PedidoAdminResposta mudarStatus(@PathVariable Long id, @Valid @RequestBody PedidoAcoesRequisicao.MudancaStatus r,
                                           Principal admin) {
        return pedidoService.mudarStatus(id, r.status(), r.observacao(), admin.getName());
    }

    @PutMapping("/pedidos/{id}/rastreio")
    public PedidoAdminResposta rastreio(@PathVariable Long id, @Valid @RequestBody PedidoAcoesRequisicao.Rastreio r) {
        return pedidoService.informarRastreio(id, r.codigo());
    }

    @PutMapping("/pedidos/{id}/frete")
    public PedidoAdminResposta frete(@PathVariable Long id, @Valid @RequestBody PedidoAcoesRequisicao.Frete r) {
        return pedidoService.ajustarFrete(id, r.valor(), r.prazoDias());
    }

    @GetMapping("/funil")
    public FunilResposta funil(@RequestParam(defaultValue = "30") int dias) {
        return funilService.resumo(dias);
    }
}
