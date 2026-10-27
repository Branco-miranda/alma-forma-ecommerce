package br.com.loja.service;

import br.com.loja.dto.ConfiguracaoRequisicao;
import br.com.loja.dto.ConfiguracaoResposta;
import br.com.loja.model.Configuracao;
import br.com.loja.repository.ConfiguracaoRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class ConfiguracaoService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private final ConfiguracaoRepository repository;

    public ConfiguracaoService(ConfiguracaoRepository repository) {
        this.repository = repository;
    }

    /** A linha única criada pela migração V3. */
    @Transactional(readOnly = true)
    public Configuracao atual() {
        return repository.findById(Configuracao.ID_UNICO)
                .orElseThrow(() -> new IllegalStateException("Configurações não encontradas (migração V3 não aplicada?)"));
    }

    @Transactional(readOnly = true)
    public ConfiguracaoResposta buscar() {
        return ConfiguracaoResposta.de(atual());
    }

    @Transactional
    public ConfiguracaoResposta atualizar(ConfiguracaoRequisicao r) {
        // Senão o preço sugerido dividiria por zero (ou daria negativo).
        if (r.margemAlvo().add(r.percentualImposto()).add(r.percentualTaxa()).compareTo(CEM) >= 0) {
            throw new CampoInvalidoException("margemAlvo",
                    "Margem alvo + imposto + taxa precisa ficar abaixo de 100%.");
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
        c.setFreteValor(r.freteValor());
        c.setFretePrazoDias(r.fretePrazoDias());
        c.setPreparoProntaEntregaDias(r.preparoProntaEntregaDias());
        c.setExpiracaoReservaMinutos(r.expiracaoReservaMinutos());
        repository.flush(); // grava agora para a resposta trazer o atualizado_em novo
        return ConfiguracaoResposta.de(c);
    }
}
