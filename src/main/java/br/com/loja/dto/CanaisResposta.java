package br.com.loja.dto;

import br.com.loja.model.Canal;
import br.com.loja.model.CanalVenda;

import java.math.BigDecimal;
import java.util.List;

/** @param estoqueSobEncomenda estoque enviado aos canais (CSV do Bling) para itens sob encomenda */
public record CanaisResposta(List<CanalResposta> canais, int estoqueSobEncomenda) {

    public record CanalResposta(Canal canal, String nome, BigDecimal comissaoPercentual, BigDecimal taxaFixa) {
    }

    public static CanaisResposta de(List<CanalVenda> canais, int estoqueSobEncomenda) {
        return new CanaisResposta(canais.stream()
                .map(c -> new CanalResposta(c.getCanal(), c.getCanal().getNome(), c.getComissaoPercentual(),
                        c.getTaxaFixa()))
                .toList(), estoqueSobEncomenda);
    }
}
