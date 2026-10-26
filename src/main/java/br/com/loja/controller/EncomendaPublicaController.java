package br.com.loja.controller;

import br.com.loja.dto.EncomendaCriadaResposta;
import br.com.loja.dto.EncomendaPublicaResposta;
import br.com.loja.dto.EncomendaRequisicao;
import br.com.loja.service.EncomendaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Rotas públicas de encomenda personalizada (sem login; POST exige o token CSRF, como todo POST).
 * O token devolvido na criação é o que dá acesso à encomenda: quem tem o link, acompanha.
 */
@RestController
@RequestMapping("/api/encomendas")
public class EncomendaPublicaController {

    private final EncomendaService service;

    public EncomendaPublicaController(EncomendaService service) {
        this.service = service;
    }

    /**
     * Formulário multipart/form-data: campos de {@link EncomendaRequisicao} + até 3 arquivos no campo
     * "imagens". O IP vem de getRemoteAddr(); atrás de um proxy reverso, configure o Spring para
     * confiar no cabeçalho X-Forwarded-For do proxy (ver README).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EncomendaCriadaResposta criar(@Valid @ModelAttribute EncomendaRequisicao requisicao,
                                         @RequestParam(value = "imagens", required = false) List<MultipartFile> imagens,
                                         HttpServletRequest request) {
        return service.criar(requisicao, imagens, request.getRemoteAddr());
    }

    @GetMapping("/{token}")
    public EncomendaPublicaResposta buscar(@PathVariable String token) {
        return service.buscarPublica(token);
    }

    @PostMapping("/{token}/aprovar")
    public EncomendaPublicaResposta aprovar(@PathVariable String token) {
        return service.aprovar(token);
    }

    @PostMapping("/{token}/recusar")
    public EncomendaPublicaResposta recusar(@PathVariable String token) {
        return service.recusar(token);
    }
}
