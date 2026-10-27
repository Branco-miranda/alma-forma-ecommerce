package br.com.loja.service;

import br.com.loja.dto.ConfiguracaoRequisicao;
import br.com.loja.dto.ConfiguracaoResposta;
import br.com.loja.model.Configuracao;
import br.com.loja.model.FreteReserva;
import br.com.loja.model.RegiaoFrete;
import br.com.loja.repository.ConfiguracaoRepository;
import br.com.loja.repository.FreteReservaRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

@Service
public class ConfiguracaoService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private final ConfiguracaoRepository repository;
    private final FreteReservaRepository reservaRepository;

    public ConfiguracaoService(ConfiguracaoRepository repository, FreteReservaRepository reservaRepository) {
        this.repository = repository;
        this.reservaRepository = reservaRepository;
    }

    /** A linha única criada pela migração V3. */
    @Transactional(readOnly = true)
    public Configuracao atual() {
        return repository.findById(Configuracao.ID_UNICO)
                .orElseThrow(() -> new IllegalStateException("Configurações não encontradas (migração V3 não aplicada?)"));
    }

    @Transactional(readOnly = true)
    public ConfiguracaoResposta buscar() {
        return ConfiguracaoResposta.de(atual(), reservaRepository.findAll());
    }

    @Transactional
    public ConfiguracaoResposta atualizar(ConfiguracaoRequisicao r) {
        // Senão o preço sugerido dividiria por zero (ou daria negativo).
        if (r.margemAlvo().add(r.percentualImposto()).add(r.percentualTaxa()).compareTo(CEM) >= 0) {
            throw new CampoInvalidoException("margemAlvo",
                    "Margem alvo + imposto + taxa precisa ficar abaixo de 100%.");
        }

        Map<RegiaoFrete, ConfiguracaoRequisicao.FreteReservaItem> porRegiao = new EnumMap<>(RegiaoFrete.class);
        for (ConfiguracaoRequisicao.FreteReservaItem item : r.freteReserva()) {
            porRegiao.put(item.regiao(), item);
        }
        if (porRegiao.size() != RegiaoFrete.values().length) {
            throw new CampoInvalidoException("freteReserva", "Informe valor e prazo de cada uma das 5 regiões, sem repetir.");
        }

        Configuracao c = atual();
        c.setPotenciaMediaW(r.potenciaMediaW());
        c.setPrecoKwh(r.precoKwh());
        c.setVolumeLarguraMm(r.volumeLarguraMm());
        c.setVolumeProfundidadeMm(r.volumeProfundidadeMm());
        c.setVolumeAlturaMm(r.volumeAlturaMm());
        c.setValorHoraMaquina(r.valorHoraMaquina());
        c.setValorHoraMaoDeObra(r.valorHoraMaoDeObra());
        c.setPercentualFalhas(r.percentualFalhas());
        c.setPercentualImposto(r.percentualImposto());
        c.setPercentualTaxa(r.percentualTaxa());
        c.setMargemAlvo(r.margemAlvo());
        c.setPercentualSinalPadrao(r.percentualSinalPadrao());
        c.setFreteGratisAtivo(r.freteGratisAtivo());
        c.setFreteGratisAcima(r.freteGratisAcima());
        for (FreteReserva linha : reservaRepository.findAll()) {
            ConfiguracaoRequisicao.FreteReservaItem item = porRegiao.get(linha.getRegiao());
            linha.alterar(item.valor(), item.prazoDias());
        }
        c.setPreparoProntaEntregaDias(r.preparoProntaEntregaDias());
        c.setExpiracaoReservaMinutos(r.expiracaoReservaMinutos());
        c.setParcelasMaximas(r.parcelasMaximas());
        repository.flush(); // grava agora para a resposta trazer o atualizado_em novo
        return ConfiguracaoResposta.de(c, reservaRepository.findAll());
    }
}
