package br.com.loja.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** IDs de todas as imagens do produto, na nova ordem desejada. */
public record OrdemImagensRequisicao(
        @NotEmpty(message = "Informe os IDs das imagens na ordem desejada.")
        List<Long> imagemIds
) {
}
