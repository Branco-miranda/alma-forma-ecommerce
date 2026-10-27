package br.com.loja.dto;

import br.com.loja.model.Filamento;

import java.math.BigDecimal;

/** @param abaixoDoMinimo true se o estoque está abaixo do mínimo (hora de comprar) */
public record FilamentoResposta(Long id, String nome, String material, String cor, BigDecimal precoKg,
                                BigDecimal estoqueGramas, BigDecimal estoqueMinimoGramas, boolean abaixoDoMinimo) {

    public static FilamentoResposta de(Filamento f) {
        return new FilamentoResposta(f.getId(), f.getNome(), f.getMaterial(), f.getCor(), f.getPrecoKg(),
                f.getEstoqueGramas(), f.getEstoqueMinimoGramas(), f.isAbaixoDoMinimo());
    }
}
