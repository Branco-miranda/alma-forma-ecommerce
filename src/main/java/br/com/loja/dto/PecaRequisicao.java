package br.com.loja.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Peça impressa do produto. Tempo, gramas e dimensões são de UMA unidade da peça.
 *
 * @param quantidade quantas unidades desta peça vão em cada produto
 */
public record PecaRequisicao(

        @NotBlank(message = "O nome da peça é obrigatório.")
        @Size(max = 120, message = "O nome da peça deve ter no máximo 120 caracteres.")
        String nome,

        @NotNull(message = "Informe a quantidade por produto.")
        @Min(value = 1, message = "A quantidade deve ser de pelo menos 1.")
        Integer quantidade,

        @NotNull(message = "Informe o tempo de impressão em minutos.")
        @Min(value = 0, message = "O tempo de impressão não pode ser negativo.")
        Integer tempoImpressaoMin,

        @NotNull(message = "Informe os gramas de filamento.")
        @DecimalMin(value = "0.00", message = "Os gramas não podem ser negativos.")
        @Digits(integer = 8, fraction = 2, message = "Os gramas devem ter no máximo 2 casas decimais.")
        BigDecimal gramas,

        @NotNull(message = "Informe a largura em mm.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A largura deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Largura inválida.")
        BigDecimal larguraMm,

        @NotNull(message = "Informe a profundidade em mm.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A profundidade deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Profundidade inválida.")
        BigDecimal profundidadeMm,

        @NotNull(message = "Informe a altura em mm.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A altura deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Altura inválida.")
        BigDecimal alturaMm
) {
}
