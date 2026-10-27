package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import br.com.loja.model.StatusPedido;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Pedido como o cliente vê pelo link. O token pode ser repassado, então NÃO traz e-mail, WhatsApp,
 * rua e número, nem nada interno (reserva de estoque, quem mudou cada status). Do endereço, só
 * cidade e estado, para o cliente conferir o destino. Campos nulos são omitidos.
 *
 * @param podePagar true se os botões de pagar (Pix ou cartão) devem aparecer
 * @param pagamento última tentativa de pagamento, enquanto o pedido aguarda pagamento
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PedidoPublicoResposta(
        StatusPedido status,
        List<Item> itens,
        BigDecimal subtotal,
        BigDecimal freteValor,
        String freteServico,
        boolean freteGratis,
        BigDecimal total,
        int prazoProducaoDias,
        int fretePrazoDias,
        LocalDate dataEstimadaEntrega,
        Instant pagarAte,
        String codigoRastreio,
        boolean podePagar,
        PagamentoPublicoResposta pagamento,
        String cidade,
        String uf,
        List<Etapa> historico,
        Instant criadoEm
) {

    public record Item(String produto, String variante, int quantidade, BigDecimal precoUnitario, BigDecimal subtotal,
                       Disponibilidade disponibilidade) {
    }

    public record Etapa(StatusPedido status, Instant data) {
    }
}
