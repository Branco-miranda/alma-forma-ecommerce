package br.com.loja.dto;

import br.com.loja.model.StatusEncomenda;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Mudança de status feita pelo admin. @param observacao opcional, vai para o histórico (interno) */
public record MudancaStatusRequisicao(

        @NotNull(message = "Informe o novo status.")
        StatusEncomenda status,

        @Size(max = 500, message = "A observação deve ter no máximo 500 caracteres.")
        String observacao
) {
}
