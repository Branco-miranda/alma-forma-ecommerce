package br.com.loja.service;

import br.com.loja.dto.FunilResposta;
import br.com.loja.model.EtapaFunil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Funil de compra: só soma +1 na etapa do dia. Não guarda IP, cookie, sessão, produto nem nada
 * que identifique alguém; por isso não precisa de consentimento (LGPD).
 */
@Service
public class FunilService {

    private final JdbcTemplate jdbcTemplate;

    public FunilService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Soma 1 na contagem da etapa no dia de hoje (no fuso da loja). Atômico, mesmo com acessos simultâneos. */
    public void registrar(EtapaFunil etapa) {
        jdbcTemplate.update("""
                INSERT INTO funil_contagens (dia, etapa, quantidade) VALUES (?, ?, 1)
                ON CONFLICT (dia, etapa) DO UPDATE SET quantidade = funil_contagens.quantidade + 1""",
                EncomendaService.hoje(), etapa.name());
    }

    /** Totais por etapa nos últimos {@code dias} dias, com a conversão de cada etapa em relação à primeira. */
    public FunilResposta resumo(int dias) {
        int periodo = Math.clamp(dias, 1, 365);
        LocalDate desde = EncomendaService.hoje().minusDays(periodo - 1L);
        Map<EtapaFunil, Long> totais = new EnumMap<>(EtapaFunil.class);
        for (EtapaFunil etapa : EtapaFunil.values()) {
            totais.put(etapa, 0L);
        }
        jdbcTemplate.query("SELECT etapa, SUM(quantidade) AS total FROM funil_contagens WHERE dia >= ? GROUP BY etapa",
                linha -> {
                    totais.put(EtapaFunil.valueOf(linha.getString("etapa")), linha.getLong("total"));
                }, desde);

        long base = totais.get(EtapaFunil.PRODUTO_VISTO);
        List<FunilResposta.Etapa> etapas = totais.entrySet().stream()
                .map(e -> new FunilResposta.Etapa(e.getKey(), e.getValue(),
                        base == 0 ? null : Math.round(e.getValue() * 10000.0 / base) / 100.0))
                .toList();
        return new FunilResposta(periodo, desde, etapas);
    }
}
