package br.com.loja.controller;

import br.com.loja.dto.EncomendaAdminResposta;
import br.com.loja.dto.EncomendaResumoResposta;
import br.com.loja.dto.EstimativaRequisicao;
import br.com.loja.dto.MudancaStatusRequisicao;
import br.com.loja.dto.NotaRequisicao;
import br.com.loja.dto.OrcamentoRequisicao;
import br.com.loja.dto.PaginaResposta;
import br.com.loja.model.StatusEncomenda;
import br.com.loja.service.EncomendaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

/**
 * Gestão de encomendas personalizadas (exige login). O e-mail do admin logado vai para o
 * histórico como autor de cada mudança.
 */
@RestController
@RequestMapping("/api/admin/encomendas")
public class EncomendaAdminController {

    private final EncomendaService service;

    public EncomendaAdminController(EncomendaService service) {
        this.service = service;
    }

    /** ?status=ORCADA&status=AGUARDANDO_SINAL filtra por um ou mais status. */
    @GetMapping
    public PaginaResposta<EncomendaResumoResposta> listar(@RequestParam(required = false) List<StatusEncomenda> status,
                                                         @RequestParam(defaultValue = "0") int pagina,
                                                         @RequestParam(defaultValue = "20") int tamanho) {
        return service.listar(status, pagina, tamanho);
    }

    @GetMapping("/{id}")
    public EncomendaAdminResposta buscar(@PathVariable Long id) {
        return service.buscarAdmin(id);
    }

    /** Estimativa interna de custo; devolve custo e preço sugerido para embasar o orçamento. */
    @PutMapping("/{id}/estimativa")
    public EncomendaAdminResposta salvarEstimativa(@PathVariable Long id, @Valid @RequestBody EstimativaRequisicao r) {
        return service.salvarEstimativa(id, r);
    }

    @PutMapping("/{id}/orcamento")
    public EncomendaAdminResposta orcar(@PathVariable Long id, @Valid @RequestBody OrcamentoRequisicao r,
                                        Principal admin) {
        return service.orcar(id, r, admin.getName());
    }

    /** Ex.: {"status": "SINAL_PAGO"} marca o sinal como pago e coloca a encomenda na fila. */
    @PostMapping("/{id}/status")
    public EncomendaAdminResposta mudarStatus(@PathVariable Long id, @Valid @RequestBody MudancaStatusRequisicao r,
                                              Principal admin) {
        return service.mudarStatus(id, r.status(), r.observacao(), admin.getName());
    }

    @PostMapping("/{id}/notas")
    @ResponseStatus(HttpStatus.CREATED)
    public EncomendaAdminResposta adicionarNota(@PathVariable Long id, @Valid @RequestBody NotaRequisicao r,
                                                Principal admin) {
        return service.adicionarNota(id, r.texto(), admin.getName());
    }

    /** Imagem de referência enviada pelo cliente (não é pública). */
    @GetMapping("/{id}/imagens/{imagemId}")
    public ResponseEntity<byte[]> imagem(@PathVariable Long id, @PathVariable Long imagemId) {
        EncomendaService.ArquivoImagem arquivo = service.lerImagem(id, imagemId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(arquivo.tipoConteudo()))
                .body(arquivo.conteudo());
    }
}
