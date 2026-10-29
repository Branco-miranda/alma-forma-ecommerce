package br.com.loja.service;

import br.com.loja.dto.CanaisRequisicao;
import br.com.loja.dto.CanaisResposta;
import br.com.loja.dto.ConfiguracaoRequisicao;
import br.com.loja.dto.ConfiguracaoResposta;
import br.com.loja.dto.DadosEmpresaRequisicao;
import br.com.loja.dto.LojaResposta;
import br.com.loja.model.Canal;
import br.com.loja.model.CanalVenda;
import br.com.loja.model.Configuracao;
import br.com.loja.model.FreteReserva;
import br.com.loja.model.RegiaoFrete;
import br.com.loja.repository.CanalVendaRepository;
import br.com.loja.repository.ConfiguracaoRepository;
import br.com.loja.repository.FreteReservaRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ConfiguracaoService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private final ConfiguracaoRepository repository;
    private final FreteReservaRepository reservaRepository;
    private final CanalVendaRepository canalRepository;
    private final String nomeLoja;

    public ConfiguracaoService(ConfiguracaoRepository repository, FreteReservaRepository reservaRepository,
                               CanalVendaRepository canalRepository, @Value("${loja.nome}") String nomeLoja) {
        this.repository = repository;
        this.reservaRepository = reservaRepository;
        this.canalRepository = canalRepository;
        this.nomeLoja = nomeLoja;
    }

    // ===================== Dados da empresa =====================

    /** Nome da loja (LOJA_NOME) e dados da empresa preenchidos no painel (rodapé e páginas legais). */
    @Transactional(readOnly = true)
    public LojaResposta dadosPublicosDaLoja() {
        Configuracao c = atual();
        return new LojaResposta(nomeLoja, c.getEmpresaRazaoSocial(), Cnpj.formatar(c.getEmpresaCnpj()),
                c.getEmpresaEmail(), c.getEmpresaWhatsapp(), c.getEmpresaEndereco());
    }

    @Transactional
    public LojaResposta atualizarEmpresa(DadosEmpresaRequisicao r) {
        String cnpj = Cnpj.normalizar(vazioParaNulo(r.cnpj()));
        if (cnpj != null && !Cnpj.valido(cnpj)) {
            throw new CampoInvalidoException("cnpj", "CNPJ inválido: confira os números (e os dígitos verificadores).");
        }
        String whatsapp = vazioParaNulo(r.whatsapp()) == null ? null : r.whatsapp().replaceAll("\\D", "");
        if (whatsapp != null && !whatsapp.matches("[0-9]{10,13}")) {
            throw new CampoInvalidoException("whatsapp", "Informe o WhatsApp com DDD, só números (ex.: 11912345678).");
        }
        String email = vazioParaNulo(r.email());
        atual().definirEmpresa(vazioParaNulo(r.razaoSocial()), cnpj,
                email == null ? null : email.toLowerCase(Locale.ROOT), whatsapp, vazioParaNulo(r.endereco()));
        return dadosPublicosDaLoja();
    }

    private static String vazioParaNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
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
        for (CanalVenda canal : canais()) {
            conferirSoma(r.margemAlvo(), r.percentualImposto(), canal.getCanal(), canal.getComissaoPercentual(),
                    "margemAlvo");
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

    // ===================== Canais de venda =====================

    /** Os 3 canais, na ordem do enum (site, Mercado Livre, Shopee). */
    @Transactional(readOnly = true)
    public List<CanalVenda> canais() {
        return canalRepository.findAll().stream().sorted(Comparator.comparing(CanalVenda::getCanal)).toList();
    }

    /** A linha do canal, criada pela migração V11. */
    @Transactional(readOnly = true)
    public CanalVenda canal(Canal canal) {
        return canalRepository.findById(canal)
                .orElseThrow(() -> new IllegalStateException("Canal " + canal + " não encontrado (migração V11 não aplicada?)"));
    }

    @Transactional(readOnly = true)
    public CanaisResposta buscarCanais() {
        return CanaisResposta.de(canais(), atual().getEstoqueCanaisSobEncomenda());
    }

    @Transactional
    public CanaisResposta atualizarCanais(CanaisRequisicao r) {
        Map<Canal, CanaisRequisicao.CanalItem> porCanal = new EnumMap<>(Canal.class);
        for (CanaisRequisicao.CanalItem item : r.canais()) {
            porCanal.put(item.canal(), item);
        }
        if (porCanal.size() != Canal.values().length) {
            throw new CampoInvalidoException("canais", "Informe comissão e taxa de cada um dos 3 canais, sem repetir.");
        }

        Configuracao c = atual();
        for (int i = 0; i < r.canais().size(); i++) {
            CanaisRequisicao.CanalItem item = r.canais().get(i);
            conferirSoma(c.getMargemAlvo(), c.getPercentualImposto(), item.canal(), item.comissaoPercentual(),
                    "canais[" + i + "].comissaoPercentual");
        }
        for (CanalVenda canal : canalRepository.findAll()) {
            CanaisRequisicao.CanalItem item = porCanal.get(canal.getCanal());
            canal.alterar(item.comissaoPercentual(), item.taxaFixa());
        }
        c.setEstoqueCanaisSobEncomenda(r.estoqueSobEncomenda());
        return CanaisResposta.de(canais(), c.getEstoqueCanaisSobEncomenda());
    }

    /** Senão o preço sugerido do canal dividiria por zero (ou daria negativo). */
    private static void conferirSoma(BigDecimal margemAlvo, BigDecimal imposto, Canal canal, BigDecimal comissao,
                                     String campo) {
        if (margemAlvo.add(imposto).add(comissao).compareTo(CEM) >= 0) {
            throw new CampoInvalidoException(campo, "Margem alvo + imposto + comissão do canal " + canal.getNome()
                    + " precisa ficar abaixo de 100%.");
        }
    }
}
