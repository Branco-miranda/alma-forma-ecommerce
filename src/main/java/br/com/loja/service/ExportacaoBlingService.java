package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.dto.ProdutoAdminResposta.PrecoCanalResposta;
import br.com.loja.model.Canal;
import br.com.loja.model.CanalVenda;
import br.com.loja.model.Configuracao;
import br.com.loja.model.CustoProducao;
import br.com.loja.model.ImagemProduto;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.repository.VarianteRepository;
import br.com.loja.service.excecao.ConflitoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Planilhas CSV para importar no Bling (sem integração direta com marketplaces). Só produtos PUBLICADOS.
 *
 * <p><b>Produtos</b> ({@link #produtosCsv}): layout de "Importar e atualizar produtos", com as 59 colunas na
 * ordem do layout padrão (o Bling não aceita colunas apagadas nem fora de lugar). Cada produto vira um
 * produto pai (código {@code AF-<id>}) e uma variação por cor ({@code Código Pai} = código do pai, descrição
 * {@code Cor:<nome>}). O preço é o do site; o de cada marketplace vai pela planilha de vínculo multiloja do
 * Bling, preenchida com {@link #precosPorCanalCsv}.
 *
 * <p>Formato: separador ";", todos os campos entre aspas, decimais com vírgula, UTF-8.
 */
@Service
public class ExportacaoBlingService {

    /** Layout padrão da planilha de produtos do Bling (A até BG). */
    static final List<String> COLUNAS_PRODUTOS = List.of(
            "ID", "Código", "Descrição", "Unidade", "NCM", "Origem", "Preço", "Valor IPI fixo", "Observações",
            "Situação", "Estoque", "Preço de custo", "Cód. no fornecedor", "Fornecedor", "Localização",
            "Estoque máximo", "Estoque mínimo", "Peso líquido (Kg)", "Peso bruto (Kg)", "GTIN/EAN",
            "GTIN/EAN da embalagem", "Largura do produto", "Altura do Produto", "Profundidade do produto",
            "Data Validade", "Descrição do Produto no Fornecedor", "Descrição Complementar", "Itens p/ caixa",
            "Produto Variação", "Tipo Produção", "Classe de enquadramento do IPI", "Código da lista de serviços",
            "Tipo do item", "Grupo de Tags/Tags", "Tributos", "Código Pai", "Código Integração", "Grupo de produtos",
            "Marca", "CEST", "Volumes", "Descrição Curta", "Cross-Docking", "URL Imagens Externas", "Link Externo",
            "Meses Garantia no Fornecedor", "Clonar dados do pai", "Condição do Produto", "Frete Grátis",
            "Número FCI", "Vídeo", "Departamento", "Unidade de Medida", "Preço de Compra",
            "Valor base ICMS ST para retenção", "Valor ICMS ST para retenção", "Valor ICMS próprio do substituto",
            "Categoria do produto", "Informações Adicionais");

    // Posições usadas (0 = coluna A). Conferidas na ajuda do Bling: B = Código, AJ = Código Pai, AR = imagens.
    private static final int CODIGO = 1;
    private static final int DESCRICAO = 2;
    private static final int UNIDADE = 3;
    private static final int ORIGEM = 5;
    private static final int PRECO = 6;
    private static final int SITUACAO = 9;
    private static final int ESTOQUE = 10;
    private static final int PESO_BRUTO = 18;
    private static final int LARGURA = 21;
    private static final int ALTURA = 22;
    private static final int PROFUNDIDADE = 23;
    private static final int CODIGO_PAI = 35;
    private static final int MARCA = 38;
    private static final int DESCRICAO_CURTA = 41;
    private static final int CROSS_DOCKING = 42;
    private static final int URL_IMAGENS = 43;

    static final List<String> COLUNAS_PRECOS = List.of(
            "Código", "Código Pai", "Produto", "Variação", "Preço Site", "Preço Mercado Livre", "Mercado Livre",
            "Preço Shopee", "Shopee");

    private static final String SEPARADOR = ";";
    private static final String FIM_DE_LINHA = "\r\n";

    private final ProdutoRepository produtoRepository;
    private final VarianteRepository varianteRepository;
    private final ConfiguracaoService configuracaoService;
    private final ProdutoMapeador mapeador;
    private final ArmazenamentoImagens armazenamento;
    private final String nomeLoja;
    private final String urlPublica;

    public ExportacaoBlingService(ProdutoRepository produtoRepository, VarianteRepository varianteRepository,
                                  ConfiguracaoService configuracaoService, ProdutoMapeador mapeador,
                                  ArmazenamentoImagens armazenamento, @Value("${loja.nome}") String nomeLoja,
                                  @Value("${loja.pagamentos.url-publica}") String urlPublica) {
        this.produtoRepository = produtoRepository;
        this.varianteRepository = varianteRepository;
        this.configuracaoService = configuracaoService;
        this.mapeador = mapeador;
        this.armazenamento = armazenamento;
        this.nomeLoja = nomeLoja;
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    @Transactional(readOnly = true)
    public String produtosCsv() {
        Configuracao configuracao = configuracaoService.atual();
        StringBuilder csv = new StringBuilder();
        linha(csv, COLUNAS_PRODUTOS);
        for (Produto produto : publicados()) {
            String codigoPai = codigoPai(produto);
            String dias = String.valueOf(EstoqueService.diasDePreparo(produto, configuracao));

            String[] pai = linhaVazia();
            pai[CODIGO] = codigoPai;
            pai[DESCRICAO] = produto.getNome();
            pai[DESCRICAO_CURTA] = produto.getDescricao() == null ? "" : produto.getDescricao();
            pai[MARCA] = nomeLoja;
            pai[URL_IMAGENS] = imagens(produto);
            preencherComuns(pai, produto, dias);
            linha(csv, Arrays.asList(pai));

            for (Variante variante : produto.getVariantes()) {
                String[] variacao = linhaVazia();
                variacao[CODIGO] = variante.getSku();
                variacao[DESCRICAO] = "Cor:" + atributo(variante.getNome());
                variacao[CODIGO_PAI] = codigoPai;
                variacao[ESTOQUE] = String.valueOf(EstoqueService.estoqueNosCanais(variante, configuracao));
                preencherComuns(variacao, produto, dias);
                linha(csv, Arrays.asList(variacao));
            }
        }
        return csv.toString();
    }

    /**
     * Preço de cada SKU em cada canal (digitado ou sugerido), para preencher a planilha de vínculo multiloja
     * que o próprio Bling exporta (ela usa o ID interno do produto no Bling, que a loja não conhece).
     */
    @Transactional(readOnly = true)
    public String precosPorCanalCsv() {
        Configuracao configuracao = configuracaoService.atual();
        List<CanalVenda> canais = configuracaoService.canais();
        StringBuilder csv = new StringBuilder();
        linha(csv, COLUNAS_PRECOS);
        for (Produto produto : publicados()) {
            Map<Variante, CustoProducao> custos = mapeador.custosPorVariante(produto, configuracao, canais);
            Map<Canal, PrecoCanalResposta> precos = mapeador.precosPorCanal(produto, custos, canais, configuracao)
                    .stream().collect(Collectors.toMap(PrecoCanalResposta::canal, p -> p));
            for (Variante variante : produto.getVariantes()) {
                PrecoCanalResposta ml = precos.get(Canal.MERCADO_LIVRE);
                PrecoCanalResposta shopee = precos.get(Canal.SHOPEE);
                linha(csv, List.of(variante.getSku(), codigoPai(produto), produto.getNome(), variante.getNome(),
                        decimal(precos.get(Canal.SITE).preco()), decimal(ml.preco()), origem(ml),
                        decimal(shopee.preco()), origem(shopee)));
            }
        }
        return csv.toString();
    }

    private List<Produto> publicados() {
        return produtoRepository.findByStatusOrderByIdAsc(StatusProduto.PUBLICADO).stream()
                .filter(p -> !p.getVariantes().isEmpty())
                .toList();
    }

    /** Dados iguais no pai e nas variações (o Bling também herdaria do pai, mas assim a linha fica completa). */
    private static void preencherComuns(String[] linha, Produto produto, String dias) {
        linha[UNIDADE] = "UN";
        linha[ORIGEM] = "0"; // nacional: fabricação própria
        linha[PRECO] = decimal(produto.getPrecoVenda());
        linha[SITUACAO] = "Ativo";
        linha[CROSS_DOCKING] = dias;
        if (produto.getPesoEmbaladoGramas() != null) {
            linha[PESO_BRUTO] = decimal(BigDecimal.valueOf(produto.getPesoEmbaladoGramas())
                    .divide(BigDecimal.valueOf(1000), 3, RoundingMode.HALF_UP));
        }
        // Embalagem: comprimento = profundidade no Bling.
        linha[LARGURA] = decimal(produto.getEmbalagemLarguraCm());
        linha[ALTURA] = decimal(produto.getEmbalagemAlturaCm());
        linha[PROFUNDIDADE] = decimal(produto.getEmbalagemComprimentoCm());
    }

    /**
     * Código do produto pai: o produto não tem SKU próprio (só as variantes), então sai do ID, que nunca
     * muda. Recusa a exportação se alguma variante usar o mesmo código como SKU.
     */
    private String codigoPai(Produto produto) {
        String codigo = "AF-" + produto.getId();
        if (varianteRepository.existsBySku(codigo)) {
            throw new ConflitoException("O SKU \"" + codigo + "\" de uma variante é igual ao código que a exportação dá "
                    + "ao produto \"" + produto.getNome() + "\" no Bling. Troque o SKU da variante e exporte de novo.");
        }
        return codigo;
    }

    /** URLs absolutas (o Bling baixa as fotos da internet), a principal primeiro, separadas por "|". */
    private String imagens(Produto produto) {
        return produto.getImagens().stream()
                .sorted(Comparator.comparing((ImagemProduto i) -> !i.isPrincipal())
                        .thenComparingInt(ImagemProduto::getOrdem).thenComparing(ImagemProduto::getId))
                .map(img -> absoluta(armazenamento.urlPublica(img.getChave())))
                .collect(Collectors.joining("|"));
    }

    private String absoluta(String url) {
        return url.startsWith("/") ? urlPublica + url : url;
    }

    /** O Bling separa atributos com ";" e nome do valor com ":" (ex.: Tamanho:P;Cor:Verde). */
    private static String atributo(String valor) {
        return valor.replace(";", ",").replace(":", " -").replaceAll("\\s+", " ").trim();
    }

    private static String origem(PrecoCanalResposta preco) {
        return preco.preco() == null ? "" : preco.digitado() ? "digitado" : "sugerido";
    }

    private static String decimal(BigDecimal valor) {
        return valor == null ? "" : valor.toPlainString().replace('.', ',');
    }

    private static String[] linhaVazia() {
        String[] linha = new String[COLUNAS_PRODUTOS.size()];
        Arrays.fill(linha, "");
        return linha;
    }

    private static void linha(StringBuilder csv, List<String> campos) {
        csv.append(campos.stream().map(ExportacaoBlingService::campo).collect(Collectors.joining(SEPARADOR)))
                .append(FIM_DE_LINHA);
    }

    /** Entre aspas, com aspas internas dobradas: quebras de linha e ";" da descrição ficam dentro do campo. */
    private static String campo(String valor) {
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }
}
