package br.com.loja.dto;

import br.com.loja.model.Filamento;

import java.math.BigDecimal;

public record FilamentoResposta(Long id, String nome, String material, String cor, BigDecimal precoKg,
                                BigDecimal estoqueGramas) {

    public static FilamentoResposta de(Filamento f) {
        return new FilamentoResposta(f.getId(), f.getNome(), f.getMaterial(), f.getCor(), f.getPrecoKg(),
                f.getEstoqueGramas());
    }
}
