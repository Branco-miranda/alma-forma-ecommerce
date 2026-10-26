package br.com.loja.controller;

import br.com.loja.dto.FilaResposta;
import br.com.loja.dto.ItemFilaRequisicao;
import br.com.loja.dto.OrdemFilaRequisicao;
import br.com.loja.dto.ProducaoRequisicao;
import br.com.loja.dto.ProducaoResposta;
import br.com.loja.service.FilaProducaoService;
import br.com.loja.service.ProducaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registro de produção e fila de produção (exige login). */
@RestController
@RequestMapping("/api/admin")
public class ProducaoController {

    private final ProducaoService producaoService;
    private final FilaProducaoService filaService;

    public ProducaoController(ProducaoService producaoService, FilaProducaoService filaService) {
        this.producaoService = producaoService;
        this.filaService = filaService;
    }

    /** Soma o estoque da variante e desconta o filamento; 409 se faltar filamento. */
    @PostMapping("/producao")
    @ResponseStatus(HttpStatus.CREATED)
    public ProducaoResposta registrarProducao(@Valid @RequestBody ProducaoRequisicao r) {
        return producaoService.registrar(r.varianteId(), r.quantidade());
    }

    @GetMapping("/fila")
    public FilaResposta listarFila() {
        return filaService.listar();
    }

    @PostMapping("/fila")
    @ResponseStatus(HttpStatus.CREATED)
    public FilaResposta adicionarNaFila(@Valid @RequestBody ItemFilaRequisicao r) {
        return filaService.adicionar(r);
    }

    @PutMapping("/fila/ordem")
    public FilaResposta reordenarFila(@Valid @RequestBody OrdemFilaRequisicao r) {
        return filaService.reordenar(r.itemIds());
    }

    @DeleteMapping("/fila/{itemId}")
    public FilaResposta removerDaFila(@PathVariable Long itemId) {
        return filaService.remover(itemId);
    }
}
