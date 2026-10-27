package br.com.loja.dto;

import br.com.loja.model.MetodoPagamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Checkout como convidado (POST /api/pedidos): só o necessário para entregar. Preço, frete e total
 * NÃO vêm daqui: o servidor calcula tudo.
 *
 * @param freteOpcao código da opção escolhida em POST /api/frete/cotar (ex.: "me-1"); o valor é recalculado
 * @param metodoPagamento Pix ou cartão: a página de pagamento do gateway abre logo depois de criar o pedido
 * @param website    campo isca anti-robô (deve vir vazio)
 */
public record PedidoRequisicao(

        @NotEmpty(message = "O carrinho está vazio.")
        @Size(max = 50, message = "O carrinho pode ter no máximo 50 itens.")
        List<CarrinhoRequisicao.@Valid @NotNull(message = "Item vazio.") Item> itens,

        @NotNull(message = "Informe seus dados.")
        @Valid
        Cliente cliente,

        @NotNull(message = "Informe o endereço de entrega.")
        @Valid
        EnderecoEntrega endereco,

        @NotBlank(message = "Escolha uma opção de frete.")
        @Size(max = 30, message = "Opção de frete inválida.")
        String freteOpcao,

        @NotNull(message = "Escolha Pix ou cartão.")
        MetodoPagamento metodoPagamento,

        String website
) {

    public record Cliente(
            @NotBlank(message = "Informe seu nome.")
            @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres.")
            String nome,

            @NotBlank(message = "Informe seu e-mail.")
            @Email(message = "E-mail inválido.")
            @Size(max = 254, message = "E-mail longo demais.")
            String email,

            @NotBlank(message = "Informe seu WhatsApp.")
            @Pattern(regexp = "^[0-9+()\\s-]{10,20}$", message = "WhatsApp inválido. Use DDD e número, ex.: (11) 91234-5678.")
            String whatsapp
    ) {
    }

    public record EnderecoEntrega(
            @NotBlank(message = "Informe o CEP.")
            @Pattern(regexp = "^[0-9]{5}-?[0-9]{3}$", message = "CEP inválido. Use 8 números, ex.: 01001-000.")
            String cep,

            @NotBlank(message = "Informe a rua.")
            @Size(max = 200, message = "Rua longa demais.")
            String logradouro,

            @NotBlank(message = "Informe o número (ou \"s/n\").")
            @Size(max = 20, message = "Número longo demais.")
            String numero,

            @Size(max = 100, message = "Complemento longo demais.")
            String complemento,

            @NotBlank(message = "Informe o bairro.")
            @Size(max = 100, message = "Bairro longo demais.")
            String bairro,

            @NotBlank(message = "Informe a cidade.")
            @Size(max = 100, message = "Cidade longa demais.")
            String cidade,

            @NotBlank(message = "Informe o estado.")
            @Pattern(regexp = "^[A-Za-z]{2}$", message = "Use a sigla do estado, ex.: SP.")
            String uf
    ) {
    }
}
