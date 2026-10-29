package br.com.loja.service;

import br.com.loja.dto.EncomendaAdminResposta;
import br.com.loja.dto.EncomendaPublicaResposta;
import br.com.loja.dto.EncomendaResumoResposta;
import br.com.loja.model.Canal;
import br.com.loja.model.CanalVenda;
import br.com.loja.model.Configuracao;
import br.com.loja.model.Encomenda;
import br.com.loja.model.EstimativaCusto;
import br.com.loja.model.Orcamento;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusEncomenda;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Converte encomendas em respostas da API. A resposta pública é montada campo a campo, de propósito:
 * nada interno (custo, estimativa, notas, autor das mudanças, contato do cliente) entra nela.
 */
@Component
public class EncomendaMapeador {

    private static final int TAMANHO_RESUMO_DESCRICAO = 120;

    private final CalculadoraDeCusto calculadora;
    private final ConfiguracaoService configuracaoService;
    private final CobrancaMapeador cobrancaMapeador;

    public EncomendaMapeador(CalculadoraDeCusto calculadora, ConfiguracaoService configuracaoService,
                             CobrancaMapeador cobrancaMapeador) {
        this.calculadora = calculadora;
        this.configuracaoService = configuracaoService;
        this.cobrancaMapeador = cobrancaMapeador;
    }

    public EncomendaPublicaResposta paraPublico(Encomenda e, LocalDate hoje) {
        EncomendaPublicaResposta.Orcamento orcamento = e.getOrcamento()
                .map(o -> new EncomendaPublicaResposta.Orcamento(o.getValorTotal(), o.getPercentualSinal(),
                        o.getValorSinal(), o.getPrazoDias(), o.getValidoAte(), o.getObservacao(), o.isVencidoEm(hoje)))
                .orElse(null);
        List<EncomendaPublicaResposta.Etapa> historico = e.getHistorico().stream()
                .map(h -> new EncomendaPublicaResposta.Etapa(h.getStatus(), h.getCriadoEm()))
                .toList();
        String produtoBase = e.getProdutoBase() == null ? null : e.getProdutoBase().getNome();
        return new EncomendaPublicaResposta(e.getStatus(), e.getDescricao(), e.getPersonalizacao(),
                e.getCorDesejada(), e.getMedidasAproximadas(), produtoBase, orcamento, podeResponder(e, hoje),
                cobrancaMapeador.podePagarSinal(e), cobrancaMapeador.publicoDaEncomenda(e), historico, e.getCriadoEm());
    }

    public EncomendaAdminResposta paraAdmin(Encomenda e, LocalDate hoje) {
        Configuracao configuracao = configuracaoService.atual();
        CanalVenda site = configuracaoService.canal(Canal.SITE);

        Produto produto = e.getProdutoBase();
        EncomendaAdminResposta.ProdutoBase produtoBase = produto == null ? null
                : new EncomendaAdminResposta.ProdutoBase(produto.getId(), produto.getNome(), produto.getSlug());
        List<EncomendaAdminResposta.VarianteCusto> variantes = produto == null ? List.of()
                : produto.getVariantes().stream()
                .map(v -> new EncomendaAdminResposta.VarianteCusto(v.getId(), v.getNome(), v.getSku(),
                        calculadora.calcular(produto, v, configuracao, site)))
                .toList();

        List<EncomendaAdminResposta.Imagem> imagens = e.getImagens().stream()
                .map(img -> new EncomendaAdminResposta.Imagem(img.getId(),
                        "/api/admin/encomendas/" + e.getId() + "/imagens/" + img.getId(),
                        img.getTipoConteudo(), img.getTamanhoBytes()))
                .toList();

        EncomendaAdminResposta.Estimativa estimativa = e.getEstimativa()
                .map(est -> paraEstimativa(e, est, configuracao, site))
                .orElse(null);

        EncomendaAdminResposta.Orcamento orcamento = e.getOrcamento()
                .map(o -> new EncomendaAdminResposta.Orcamento(o.getValorTotal(), o.getPercentualSinal(),
                        o.getValorSinal(), o.getPrazoDias(), o.getValidoAte(), o.getObservacao(), o.getOrcadoEm(),
                        o.isVencidoEm(hoje)))
                .orElse(null);

        // Página de acompanhamento da vitrine (o token vai na URL; a página não manda Referer para fora).
        return new EncomendaAdminResposta(e.getId(), e.getToken(), "/acompanhar.html?token=" + e.getToken(), e.getStatus(),
                e.getStatus().proximosPermitidos(),
                new EncomendaAdminResposta.Cliente(e.getClienteNome(), e.getClienteEmail(), e.getClienteWhatsapp()),
                produtoBase, variantes, e.getDescricao(), e.getPersonalizacao(), e.getCorDesejada(),
                e.getMedidasAproximadas(), imagens, estimativa, orcamento, cobrancaMapeador.daEncomenda(e),
                configuracao.getPercentualSinalPadrao(),
                e.getHistorico().stream()
                        .map(h -> new EncomendaAdminResposta.Historico(h.getStatus(), h.getAutor(), h.getObservacao(),
                                h.getCriadoEm()))
                        .toList(),
                e.getNotas().stream()
                        .map(n -> new EncomendaAdminResposta.Nota(n.getId(), n.getTexto(), n.getAutor(), n.getCriadoEm()))
                        .toList(),
                e.getCriadoEm(), e.getAtualizadoEm());
    }

    public EncomendaResumoResposta paraResumo(Encomenda e) {
        String descricao = e.getDescricao().length() > TAMANHO_RESUMO_DESCRICAO
                ? e.getDescricao().substring(0, TAMANHO_RESUMO_DESCRICAO) + "…"
                : e.getDescricao();
        return new EncomendaResumoResposta(e.getId(), e.getStatus(), e.getClienteNome(), descricao,
                e.getOrcamento().map(Orcamento::getValorTotal).orElse(null), e.getCriadoEm());
    }

    private EncomendaAdminResposta.Estimativa paraEstimativa(Encomenda e, EstimativaCusto est, Configuracao configuracao,
                                                             CanalVenda site) {
        List<EncomendaAdminResposta.FilamentoPrevisto> filamentos = e.getFilamentosEstimados().stream()
                .map(f -> new EncomendaAdminResposta.FilamentoPrevisto(f.getFilamento().getId(),
                        f.getFilamento().getNome(), f.getGramas()))
                .toList();
        return new EncomendaAdminResposta.Estimativa(est.getTempoImpressaoMin(), est.getTempoMontagemMin(),
                est.getCustoEmbalagem(), est.getCustoComponentes(), filamentos,
                calculadora.calcular(est, e.getFilamentosEstimados(), configuracao, site));
    }

    static boolean podeResponder(Encomenda e, LocalDate hoje) {
        return e.getStatus() == StatusEncomenda.ORCADA
                && e.getOrcamento().map(o -> !o.isVencidoEm(hoje)).orElse(false);
    }
}
