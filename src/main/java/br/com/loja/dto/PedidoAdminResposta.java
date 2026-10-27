package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import br.com.loja.model.OrigemFrete;
import br.com.loja.model.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Pedido completo, como o admin vê. */
public record PedidoAdminResposta(
        Long id,
        String token,
        String linkAcompanhamento,
        StatusPedido status,
        Set<StatusPedido> proximosStatus,
        Cliente cliente,
        Endereco endereco,
        List<Item> itens,
        BigDecimal subtotal,
        BigDecimal freteValor,
        int fretePrazoDias,
        Frete frete,
        int prazoProducaoDias,
        BigDecimal total,
        LocalDate dataEstimadaEntrega,
        Instant pagarAte,
        String codigoRastreio,
        List<CobrancaAdminResposta> cobrancas,
        List<Historico> historico,
        Instant criadoEm,
        Instant atualizadoEm
) {

    public record Cliente(String nome, String email, String whatsapp) {
    }

    public record Endereco(String cep, String logradouro, String numero, String complemento, String bairro,
                           String cidade, String uf) {
    }

    /** @param estoqueReservado peças prontas tiradas do estoque para este item (voltam se cancelar) */
    public record Item(Long varianteId, String sku, String produto, String variante, Disponibilidade disponibilidade,
                       Integer prazoProducaoDias, int quantidade, BigDecimal precoUnitario, BigDecimal subtotal,
                       int estoqueReservado) {
    }

    /**
     * Frete escolhido no checkout e a caixa usada no cálculo: são os dados para emitir a etiqueta no
     * painel do Melhor Envio. O pacote é nulo nos pedidos anteriores à etapa 5.
     */
    public record Frete(String servico, String codigo, OrigemFrete origem, boolean gratis, Pacote pacote) {
    }

    public record Pacote(int pesoGramas, BigDecimal comprimentoCm, BigDecimal larguraCm, BigDecimal alturaCm) {
    }

    public record Historico(StatusPedido status, String autor, String observacao, Instant data) {
    }
}
