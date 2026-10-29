package br.com.loja.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Dados públicos da loja (GET /api/loja): nome (de LOJA_NOME) e dados da empresa preenchidos nas
 * Configurações do painel, para o rodapé e as páginas legais. Campos vazios são omitidos.
 *
 * @param cnpj     já formatado (12.345.678/0001-95)
 * @param whatsapp só números, com DDD
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LojaResposta(String nome, String razaoSocial, String cnpj, String email, String whatsapp,
                           String endereco) {

    public LojaResposta(String nome) {
        this(nome, null, null, null, null, null);
    }
}
