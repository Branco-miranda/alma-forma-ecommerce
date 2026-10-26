package br.com.loja.controller;

import br.com.loja.dto.FilamentoRequisicao;
import br.com.loja.dto.FilamentoResposta;
import br.com.loja.service.FilamentoService;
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

import java.util.List;

/** Cadastro e estoque de filamentos (exige login). */
@RestController
@RequestMapping("/api/admin/filamentos")
public class FilamentoController {

    private final FilamentoService service;

    public FilamentoController(FilamentoService service) {
        this.service = service;
    }

    @GetMapping
    public List<FilamentoResposta> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public FilamentoResposta buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FilamentoResposta criar(@Valid @RequestBody FilamentoRequisicao r) {
        return service.criar(r);
    }

    @PutMapping("/{id}")
    public FilamentoResposta atualizar(@PathVariable Long id, @Valid @RequestBody FilamentoRequisicao r) {
        return service.atualizar(id, r);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }
}
