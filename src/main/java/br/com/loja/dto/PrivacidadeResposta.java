package br.com.loja.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * O que a loja guarda de um cliente (busca pelo e-mail no painel), antes de anonimizar.
 *
 * @param conversas      conversas do chat em que o e-mail aparece escrito (o chat é anônimo)
 * @param podeAnonimizar false enquanto houver pedido ou encomenda em andamento
 */
public record PrivacidadeResposta(String email, List<Item> pedidos, List<Item> encomendas, int imagens, int conversas,
                                  boolean podeAnonimizar) {

    /** @param emAndamento ainda não terminou (precisa concluir ou cancelar antes de anonimizar) */
    public record Item(Long id, String status, Instant criadoEm, BigDecimal valor, boolean emAndamento) {
    }

    /** Quanto foi alterado. */
    public record Resultado(int pedidos, int encomendas, int imagens, int conversas) {
    }
}
