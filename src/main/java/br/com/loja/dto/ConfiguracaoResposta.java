package br.com.loja.dto;

import br.com.loja.model.Configuracao;

import java.math.BigDecimal;
import java.time.Instant;

public record ConfiguracaoResposta(
        BigDecimal potenciaMediaW,
        BigDecimal precoKwh,
        BigDecimal volumeLarguraMm,
        BigDecimal volumeProfundidadeMm,
        BigDecimal volumeAlturaMm,
        BigDecimal valorHoraMaquina,
        BigDecimal valorHoraMaoDeObra,
        BigDecimal percentualFalhas,
        BigDecimal percentualImposto,
        BigDecimal percentualTaxa,
        BigDecimal margemAlvo,
        BigDecimal percentualSinalPadrao,
        BigDecimal freteValor,
        int fretePrazoDias,
        int preparoProntaEntregaDias,
        int expiracaoReservaMinutos,
        Instant atualizadoEm
) {

    public static ConfiguracaoResposta de(Configuracao c) {
        return new ConfiguracaoResposta(c.getPotenciaMediaW(), c.getPrecoKwh(), c.getVolumeLarguraMm(),
                c.getVolumeProfundidadeMm(), c.getVolumeAlturaMm(), c.getValorHoraMaquina(),
                c.getValorHoraMaoDeObra(), c.getPercentualFalhas(), c.getPercentualImposto(),
                c.getPercentualTaxa(), c.getMargemAlvo(), c.getPercentualSinalPadrao(), c.getFreteValor(),
                c.getFretePrazoDias(), c.getPreparoProntaEntregaDias(), c.getExpiracaoReservaMinutos(),
                c.getAtualizadoEm());
    }
}
