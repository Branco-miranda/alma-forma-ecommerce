package br.com.loja.dto;

import br.com.loja.model.Administrador;

/** Dados públicos do administrador. Nunca expõe o hash da senha. */
public record AdministradorResposta(Long id, String nome, String email) {

    public static AdministradorResposta de(Administrador admin) {
        return new AdministradorResposta(admin.getId(), admin.getNome(), admin.getEmail());
    }
}
