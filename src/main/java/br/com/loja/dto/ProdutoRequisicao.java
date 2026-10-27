package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import br.com.loja.model.OrigemModelo;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Corpo JSON para criar (POST) ou editar (PUT) um produto. Status, peças, variantes, componentes
 * e imagens têm endpoints próprios.
 *
 * @param slug              opcional; se vier vazio na criação, é gerado a partir do nome. Na
 *                          edição, vazio mantém o slug atual (mudar o slug muda a URL na vitrine).
 * @param disponibilidade   opcional; padrão EM_ESTOQUE
 * @param prazoProducaoDias obrigatório se SOB_ENCOMENDA (conferido no ProdutoService)
 * @param origemModelo      opcional; padrão PROPRIO
 * @param pesoEmbaladoGramas opcional, mas sem peso e medidas da embalagem o frete não é calculado
 */
public record ProdutoRequisicao(

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 200, message = "O nome deve ter no máximo 200 caracteres.")
        String nome,

        @Size(max = 200, message = "O slug deve ter no máximo 200 caracteres.")
        @Pattern(regexp = "^(|[a-z0-9]+(-[a-z0-9]+)*)$",
                message = "O slug deve ter só letras minúsculas sem acento, números e hífens (ex.: vaso-canelado).")
        String slug,

        @Size(max = 20000, message = "A descrição deve ter no máximo 20000 caracteres.")
        String descricao,

        // Digits impede mais de 2 casas decimais: rejeitamos em vez de arredondar escondido.
        @NotNull(message = "O preço de venda é obrigatório.")
        @DecimalMin(value = "0.00", inclusive = false, message = "O preço de venda deve ser maior que zero.")
        @Digits(integer = 10, fraction = 2, message = "O preço de venda deve ter no máximo 2 casas decimais.")
        BigDecimal precoVenda,

        Disponibilidade disponibilidade,

        @Min(value = 1, message = "O prazo de produção deve ser de pelo menos 1 dia.")
        @Max(value = 365, message = "O prazo de produção deve ser de no máximo 365 dias.")
        Integer prazoProducaoDias,

        @Size(max = 5000, message = "As observações de preparo devem ter no máximo 5000 caracteres.")
        String observacoesPreparo,

        @Min(value = 0, message = "O tempo de montagem não pode ser negativo.")
        Integer tempoMontagemMin,

        @DecimalMin(value = "0.00", message = "O custo de embalagem não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O custo de embalagem deve ter no máximo 2 casas decimais.")
        BigDecimal custoEmbalagem,

        @Min(value = 1, message = "O peso deve ser de pelo menos 1 g.")
        @Max(value = 30000, message = "O peso deve ser de no máximo 30000 g (30 kg).")
        Integer pesoEmbaladoGramas,

        @DecimalMin(value = "0.1", message = "O comprimento deve ser de pelo menos 0,1 cm.")
        @DecimalMax(value = "200.0", message = "O comprimento deve ser de no máximo 200 cm.")
        @Digits(integer = 3, fraction = 1, message = "Use no máximo 1 casa decimal (ex.: 12,5).")
        BigDecimal embalagemComprimentoCm,

        @DecimalMin(value = "0.1", message = "A largura deve ser de pelo menos 0,1 cm.")
        @DecimalMax(value = "200.0", message = "A largura deve ser de no máximo 200 cm.")
        @Digits(integer = 3, fraction = 1, message = "Use no máximo 1 casa decimal (ex.: 12,5).")
        BigDecimal embalagemLarguraCm,

        @DecimalMin(value = "0.1", message = "A altura deve ser de pelo menos 0,1 cm.")
        @DecimalMax(value = "200.0", message = "A altura deve ser de no máximo 200 cm.")
        @Digits(integer = 3, fraction = 1, message = "Use no máximo 1 casa decimal (ex.: 12,5).")
        BigDecimal embalagemAlturaCm,

        OrigemModelo origemModelo,

        @Size(max = 120, message = "O tipo de licença deve ter no máximo 120 caracteres.")
        String tipoLicenca,

        // Só http(s): impede links "javascript:..." que executariam código quando o painel exibir o link.
        @Size(max = 2048, message = "O link do modelo deve ter no máximo 2048 caracteres.")
        @Pattern(regexp = "^(|https?://\\S+)$", message = "O link do modelo deve começar com http:// ou https://.")
        String linkModelo,

        @Size(max = 200, message = "O crédito do autor deve ter no máximo 200 caracteres.")
        String creditoAutor
) {
}
