package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.dto.ImagemResposta;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.dto.ProdutoAdminResposta.ComponenteResposta;
import br.com.loja.dto.ProdutoAdminResposta.FilamentoDaPecaResposta;
import br.com.loja.dto.ProdutoAdminResposta.PecaResposta;
import br.com.loja.dto.ProdutoAdminResposta.VarianteResposta;
import br.com.loja.dto.ProdutoPublicoResposta;
import br.com.loja.dto.ProdutoPublicoResposta.VariantePublicaResposta;
import br.com.loja.dto.ProdutoResumoPublicoResposta;
import br.com.loja.model.Configuracao;
import br.com.loja.model.CustoProducao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.ImagemProduto;
import br.com.loja.model.Margem;
import br.com.loja.model.Peca;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Converte entidades em respostas da API. É chamado dentro das transações dos services, porque as
 * listas (imagens, peças, variantes...) são carregadas sob demanda (lazy) e o "open session in
 * view" está desligado.
 */
@Component
public class ProdutoMapeador {

    private static final Comparator<ImagemProduto> ORDEM_EXIBICAO =
            Comparator.comparingInt(ImagemProduto::getOrdem).thenComparing(ImagemProduto::getId);

    private final ArmazenamentoImagens armazenamento;
    private final ConfiguracaoService configuracaoService;
    private final CalculadoraDeCusto calculadora;

    public ProdutoMapeador(ArmazenamentoImagens armazenamento, ConfiguracaoService configuracaoService,
                           CalculadoraDeCusto calculadora) {
        this.armazenamento = armazenamento;
        this.configuracaoService = configuracaoService;
        this.calculadora = calculadora;
    }

    public ProdutoAdminResposta paraAdmin(Produto produto) {
        Configuracao configuracao = configuracaoService.atual();

        List<ImagemResposta> imagens = imagensOrdenadas(produto).stream()
                .map(img -> new ImagemResposta(img.getId(), armazenamento.urlPublica(img.getChave()),
                        img.getOrdem(), img.isPrincipal()))
                .toList();
        List<PecaResposta> pecas = produto.getPecas().stream()
                .map(p -> new PecaResposta(p.getId(), p.getNome(), p.getQuantidade(), p.getTempoImpressaoMin(),
                        p.getGramas(), p.getLarguraMm(), p.getProfundidadeMm(), p.getAlturaMm(),
                        p.cabeNoVolume(configuracao)))
                .toList();
        List<ComponenteResposta> componentes = produto.getComponentes().stream()
                .map(c -> new ComponenteResposta(c.getId(), c.getNome(), c.getQuantidade(), c.getCustoUnitario(),
                        c.getCustoTotal()))
                .toList();
        List<VarianteResposta> variantes = produto.getVariantes().stream()
                .map(v -> paraVarianteAdmin(produto, v, configuracao))
                .toList();

        return new ProdutoAdminResposta(produto.getId(), produto.getNome(), produto.getSlug(), produto.getDescricao(),
                produto.getPrecoVenda(), produto.getStatus(), produto.getDisponibilidade(),
                produto.getPrazoProducaoDias(), produto.getObservacoesPreparo(), produto.getTempoMontagemMin(),
                produto.getCustoEmbalagem(), produto.getPesoEmbaladoGramas(), produto.getEmbalagemComprimentoCm(),
                produto.getEmbalagemLarguraCm(), produto.getEmbalagemAlturaCm(), produto.getOrigemModelo(),
                produto.getTipoLicenca(),
                produto.getLinkModelo(), produto.getCreditoAutor(), produto.getTempoImpressaoTotalMin(), pecas,
                componentes, variantes, imagens, produto.getCriadoEm(), produto.getAtualizadoEm(),
                avisos(produto, variantes, configuracao));
    }

    public ProdutoPublicoResposta paraPublico(Produto produto) {
        boolean sobEncomenda = produto.getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA;
        List<VariantePublicaResposta> variantes = produto.getVariantes().stream()
                // Sob encomenda: "disponivel" fica nulo (omitido) para não revelar o estoque.
                .map(v -> new VariantePublicaResposta(v.getNome(), v.getSku(), sobEncomenda ? null : v.getEstoque() > 0))
                .toList();
        List<String> imagens = imagensOrdenadas(produto).stream()
                .map(img -> armazenamento.urlPublica(img.getChave()))
                .toList();
        return new ProdutoPublicoResposta(produto.getSlug(), produto.getNome(), produto.getDescricao(),
                produto.getPrecoVenda(), produto.getDisponibilidade(), prazoPublico(produto), variantes,
                urlImagemPrincipal(produto), imagens);
    }

    public ProdutoResumoPublicoResposta paraResumoPublico(Produto produto) {
        return new ProdutoResumoPublicoResposta(produto.getSlug(), produto.getNome(), produto.getPrecoVenda(),
                produto.getDisponibilidade(), prazoPublico(produto), urlImagemPrincipal(produto),
                produto.getVariantes().stream().map(Variante::getNome).toList());
    }

    private VarianteResposta paraVarianteAdmin(Produto produto, Variante variante, Configuracao configuracao) {
        List<FilamentoDaPecaResposta> filamentos = variante.getFilamentos().stream()
                .map(f -> new FilamentoDaPecaResposta(f.getPeca().getId(), f.getPeca().getNome(),
                        f.getFilamento().getId(), f.getFilamento().getNome()))
                .toList();
        CustoProducao custo = calculadora.calcular(produto, variante, configuracao);
        return new VarianteResposta(variante.getId(), variante.getNome(), variante.getSku(), variante.getEstoque(),
                filamentos, custo, Margem.calcular(produto.getPrecoVenda(), custo.total()));
    }

    /** Alertas que não bloqueiam a operação, apenas chamam a atenção do admin. */
    private List<String> avisos(Produto produto, List<VarianteResposta> variantes, Configuracao configuracao) {
        List<String> avisos = new ArrayList<>();

        for (Peca peca : produto.getPecas()) {
            if (!peca.cabeNoVolume(configuracao)) {
                avisos.add("A peça \"" + peca.getNome() + "\" (" + dimensoes(peca.getLarguraMm(),
                        peca.getProfundidadeMm(), peca.getAlturaMm()) + ") passa do volume de impressão ("
                        + dimensoes(configuracao.getVolumeLarguraMm(), configuracao.getVolumeProfundidadeMm(),
                        configuracao.getVolumeAlturaMm()) + "). Confira a orientação ou divida a peça.");
            }
        }

        if (!produto.temDadosDeFrete()) {
            avisos.add("Faltam o peso ou as medidas da embalagem: sem eles o frete não é calculado e o cliente "
                    + "não consegue finalizar a compra deste produto.");
        }

        if (variantes.isEmpty()) {
            avisos.add("O produto ainda não tem variantes de cor; cadastre de 1 a " + Produto.MAXIMO_VARIANTES
                    + " para poder publicar.");
        }
        for (Variante variante : produto.getVariantes()) {
            List<String> pecasSemFilamento = produto.getPecas().stream()
                    .filter(peca -> variante.filamentoDa(peca).isEmpty())
                    .map(Peca::getNome)
                    .toList();
            if (!pecasSemFilamento.isEmpty()) {
                avisos.add("Variante \"" + variante.getNome() + "\": falta definir o filamento de "
                        + String.join(", ", pecasSemFilamento) + ". O custo está incompleto.");
            }
        }
        for (VarianteResposta variante : variantes) {
            Margem margem = variante.margem();
            if (margem.isPrejuizo()) {
                avisos.add("Variante \"" + variante.nome() + "\": o preço de venda (" + reais(produto.getPrecoVenda())
                        + ") está abaixo do custo (" + reais(variante.custo().total()) + "): cada venda dará prejuízo de "
                        + reais(margem.valor().negate()) + ".");
            }
        }

        if (produto.getStatus() == StatusProduto.PUBLICADO && produto.getImagens().isEmpty()) {
            avisos.add("O produto está publicado sem nenhuma imagem.");
        }
        return avisos;
    }

    private static Integer prazoPublico(Produto produto) {
        return produto.getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA ? produto.getPrazoProducaoDias() : null;
    }

    private List<ImagemProduto> imagensOrdenadas(Produto produto) {
        return produto.getImagens().stream().sorted(ORDEM_EXIBICAO).toList();
    }

    private String urlImagemPrincipal(Produto produto) {
        return produto.getImagemPrincipal().map(img -> armazenamento.urlPublica(img.getChave())).orElse(null);
    }

    private static String dimensoes(BigDecimal largura, BigDecimal profundidade, BigDecimal altura) {
        return largura.stripTrailingZeros().toPlainString() + " × " + profundidade.stripTrailingZeros().toPlainString()
                + " × " + altura.stripTrailingZeros().toPlainString() + " mm";
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
    }
}
