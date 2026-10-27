package br.com.loja.dto;

import br.com.loja.model.StatusEncomenda;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Encomenda como o cliente vê pelo link de acompanhamento. Propositalmente SEM custo,
 * estimativa, notas internas, quem mudou cada status e contato (e-mail/WhatsApp): o token pode
 * ser repassado, então ele não deve revelar mais que o necessário. Campos nulos são omitidos.
 *
 * @param podeResponder  true enquanto o orçamento pode ser aprovado ou recusado
 * @param podePagarSinal true se os botões de pagar o sinal (Pix ou cartão) devem aparecer
 * @param pagamento      última tentativa de pagamento do sinal, enquanto ele é aguardado
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EncomendaPublicaResposta(
        StatusEncomenda status,
        String descricao,
        String personalizacao,
        String corDesejada,
        String medidasAproximadas,
        String produtoBase,
        Orcamento orcamento,
        boolean podeResponder,
        boolean podePagarSinal,
        PagamentoPublicoResposta pagamento,
        List<Etapa> historico,
        Instant criadoEm
) {

    /** @param vencido true se a validade já passou (aí é preciso pedir um novo orçamento) */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Orcamento(BigDecimal valorTotal, BigDecimal percentualSinal, BigDecimal valorSinal,
                            Integer prazoDias, LocalDate validoAte, String observacao, boolean vencido) {
    }

    public record Etapa(StatusEncomenda status, Instant data) {
    }
}
