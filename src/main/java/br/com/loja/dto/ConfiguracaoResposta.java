package br.com.loja.dto;

import br.com.loja.model.Configuracao;
import br.com.loja.model.FreteReserva;
import br.com.loja.model.RegiaoFrete;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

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
        boolean freteGratisAtivo,
        BigDecimal freteGratisAcima,
        List<FreteReservaResposta> freteReserva,
        int preparoProntaEntregaDias,
        int expiracaoReservaMinutos,
        int parcelasMaximas,
        Instant atualizadoEm
) {

    /** @param nomeRegiao nome para exibir (ex.: "Centro-Oeste") */
    public record FreteReservaResposta(RegiaoFrete regiao, String nomeRegiao, BigDecimal valor, int prazoDias) {
    }

    public static ConfiguracaoResposta de(Configuracao c, List<FreteReserva> reserva) {
        List<FreteReservaResposta> linhas = reserva.stream()
                .sorted(Comparator.comparing(FreteReserva::getRegiao))
                .map(r -> new FreteReservaResposta(r.getRegiao(), r.getRegiao().getNome(), r.getValor(), r.getPrazoDias()))
                .toList();
        return new ConfiguracaoResposta(c.getPotenciaMediaW(), c.getPrecoKwh(), c.getVolumeLarguraMm(),
                c.getVolumeProfundidadeMm(), c.getVolumeAlturaMm(), c.getValorHoraMaquina(),
                c.getValorHoraMaoDeObra(), c.getPercentualFalhas(), c.getPercentualImposto(),
                c.getPercentualTaxa(), c.getMargemAlvo(), c.getPercentualSinalPadrao(), c.isFreteGratisAtivo(),
                c.getFreteGratisAcima(), linhas, c.getPreparoProntaEntregaDias(), c.getExpiracaoReservaMinutos(),
                c.getParcelasMaximas(), c.getAtualizadoEm());
    }
}
