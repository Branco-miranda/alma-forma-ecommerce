package br.com.loja.controller;

import br.com.loja.dto.LojaResposta;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dados públicos da loja, usados pela vitrine (ex.: título da página). Sem login. */
@RestController
public class LojaController {

    private final String nome;

    public LojaController(@Value("${loja.nome}") String nome) {
        this.nome = nome;
    }

    @GetMapping("/api/loja")
    public LojaResposta loja() {
        return new LojaResposta(nome);
    }
}
