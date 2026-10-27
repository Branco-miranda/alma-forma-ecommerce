package br.com.loja.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Campos do formulário público de encomenda (POST /api/encomendas, multipart/form-data). As
 * imagens de referência vêm à parte, no campo "imagens".
 *
 * @param produtoBaseId opcional: produto PUBLICADO do catálogo usado como ponto de partida
 * @param produtoBaseSlug opcional: o mesmo, pelo slug (vale o ID se vierem os dois)
 * @param website       campo isca anti-robô: fica escondido no formulário, então pessoas o deixam
 *                      vazio; robôs que preenchem todos os campos se denunciam
 */
public record EncomendaRequisicao(

        @NotBlank(message = "Informe seu nome.")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres.")
        String nome,

        @NotBlank(message = "Informe seu e-mail.")
        @Email(message = "E-mail inválido.")
        @Size(max = 254, message = "O e-mail deve ter no máximo 254 caracteres.")
        String email,

        @NotBlank(message = "Informe seu WhatsApp.")
        @Pattern(regexp = "^[0-9+()\\s-]{10,20}$", message = "WhatsApp inválido. Use DDD e número, ex.: (11) 91234-5678.")
        String whatsapp,

        Long produtoBaseId,

        // Alternativa ao ID, usada pela vitrine (que só conhece o slug dos produtos).
        @Size(max = 200, message = "Produto inválido.")
        String produtoBaseSlug,

        @NotBlank(message = "Descreva o que você quer.")
        @Size(max = 5000, message = "A descrição deve ter no máximo 5000 caracteres.")
        String descricao,

        @Size(max = 500, message = "A personalização deve ter no máximo 500 caracteres.")
        String personalizacao,

        @Size(max = 120, message = "A cor deve ter no máximo 120 caracteres.")
        String corDesejada,

        @Size(max = 200, message = "As medidas devem ter no máximo 200 caracteres.")
        String medidasAproximadas,

        String website
) {
}
