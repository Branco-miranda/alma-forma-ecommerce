package br.com.loja.dto;

import br.com.loja.model.OrigemFrete;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Opções de frete calculadas no servidor. Nada de custo, peso interno ou estoque.
 *
 * @param origem           MELHOR_ENVIO ou TABELA_RESERVA (quando o serviço falhou ou não atendeu o CEP)
 * @param aviso            mensagem para o cliente quando a reserva foi usada
 * @param freteGratisAcima valor de produtos a partir do qual a opção mais barata sai grátis (nulo = desligado)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CotacaoFreteResposta(OrigemFrete origem, String aviso, BigDecimal subtotal, int prazoProducaoDias,
                                   BigDecimal freteGratisAcima, List<Opcao> opcoes) {

    /**
     * @param codigo         o que o checkout manda de volta em "freteOpcao" ao criar o pedido
     * @param prazoFreteDias dias úteis de transporte
     * @param prazoTotalDias produção/preparo + transporte, em dias úteis
     * @param total          produtos + este frete
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Opcao(String codigo, String servico, String transportadora, BigDecimal preco, boolean gratis,
                        int prazoFreteDias, int prazoTotalDias, LocalDate dataEstimadaEntrega, BigDecimal total) {
    }
}
