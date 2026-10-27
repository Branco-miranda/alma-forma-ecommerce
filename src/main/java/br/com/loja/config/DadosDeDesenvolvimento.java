package br.com.loja.config;

import br.com.loja.dto.ComponenteRequisicao;
import br.com.loja.dto.FilamentoRequisicao;
import br.com.loja.dto.PecaRequisicao;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.dto.ProdutoRequisicao;
import br.com.loja.dto.VarianteRequisicao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.OrigemModelo;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.service.ComposicaoProdutoService;
import br.com.loja.service.FilamentoService;
import br.com.loja.service.ProducaoService;
import br.com.loja.service.ProdutoService;
import br.com.loja.service.VarianteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Dados de exemplo para desenvolvimento: filamentos e 10 produtos em RASCUNHO, com valores
 * FICTÍCIOS. Só existe no perfil "dev" (ex.: ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev)
 * e só roda se ainda não houver nenhum produto, então nunca duplica nem sobrescreve nada.
 *
 * <p>Usa os mesmos services da API, então os dados passam pelas mesmas validações. Para os produtos
 * em estoque, registra uma produção, o que também desconta o filamento.
 */
@Component
@Profile("dev")
public class DadosDeDesenvolvimento implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DadosDeDesenvolvimento.class);

    private final ProdutoRepository produtoRepository;
    private final FilamentoService filamentoService;
    private final ProdutoService produtoService;
    private final ComposicaoProdutoService composicaoService;
    private final VarianteService varianteService;
    private final ProducaoService producaoService;

    private final Map<String, Long> filamentos = new HashMap<>();

    public DadosDeDesenvolvimento(ProdutoRepository produtoRepository, FilamentoService filamentoService,
                                  ProdutoService produtoService, ComposicaoProdutoService composicaoService,
                                  VarianteService varianteService, ProducaoService producaoService) {
        this.produtoRepository = produtoRepository;
        this.filamentoService = filamentoService;
        this.produtoService = produtoService;
        this.composicaoService = composicaoService;
        this.varianteService = varianteService;
        this.producaoService = producaoService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (produtoRepository.count() > 0) {
            log.info("Seed de desenvolvimento ignorado: já existem produtos.");
            return;
        }
        criarFilamentos();
        criarProdutosEmEstoque();
        criarProdutosSobEncomenda();
        log.info("Seed de desenvolvimento criado: {} filamentos e 10 produtos em rascunho.", filamentos.size());
    }

    private void criarFilamentos() {
        filamento("PLA Branco", "Branco", "99.90");
        filamento("PLA Preto", "Preto", "99.90");
        filamento("PLA Cinza", "Cinza", "99.90");
        filamento("PLA Marrom", "Marrom", "109.90");
        filamento("PLA Bege", "Bege", "109.90");
        filamento("PLA Verde Sálvia", "Verde sálvia", "119.90");
        filamento("PLA Terracota", "Terracota", "119.90");
        // Pouco estoque de propósito, para o painel mostrar o aviso de "abaixo do mínimo" (250 g).
        filamento("PLA Rosa", "Rosa", "119.90", "220");
    }

    private void criarProdutosEmEstoque() {
        new Produto("Suporte para celular/carregador", "49.90",
                "Suporte de mesa para celular com passagem para o cabo do carregador.")
                .montagem(5, "2.50")
                .peca("Base", 1, 150, "45", "90", "80", "20")
                .peca("Apoio", 1, 90, "25", "80", "15", "110")
                .componente("Pés de silicone adesivos", "4", "0.25")
                .variante("Branco", "SUP-CEL-BR", "PLA Branco", "PLA Branco")
                .variante("Preto", "SUP-CEL-PT", "PLA Preto", "PLA Preto")
                .variante("Branco e bege", "SUP-CEL-BB", "PLA Branco", "PLA Bege")
                .produzir(0, 3).produzir(1, 2)
                .criar();

        new Produto("Porta-cápsulas de café", "79.90",
                "Torre para cápsulas de café com tampa, para deixar a bancada organizada.")
                .montagem(3, "4.00")
                .peca("Torre", 1, 300, "120", "100", "100", "170")
                .peca("Tampa", 1, 40, "15", "100", "100", "10")
                .variante("Preto", "CAPS-PT", "PLA Preto", "PLA Preto")
                .variante("Branco", "CAPS-BR", "PLA Branco", "PLA Branco")
                .produzir(0, 2)
                .criar();

        new Produto("Medidor de ração com pata", "34.90",
                "Concha medidora de ração com detalhe de patinha encaixado no cabo.")
                .montagem(5, "1.50")
                .peca("Concha", 1, 120, "40", "80", "150", "60")
                .peca("Pata decorativa", 1, 20, "5", "30", "30", "4")
                .variante("Bege e marrom", "MED-RAC-BM", "PLA Bege", "PLA Marrom")
                .variante("Branco e rosa", "MED-RAC-BR", "PLA Branco", "PLA Rosa")
                .produzir(0, 4).produzir(1, 2)
                .criar();

        new Produto("Bandeja organizadora vazada", "59.90",
                "Bandeja com fundo vazado para chaves, joias e pequenos objetos.")
                .montagem(0, "3.00")
                .peca("Bandeja", 1, 240, "90", "175", "120", "25")
                .variante("Branco", "BAND-BR", "PLA Branco")
                .variante("Verde sálvia", "BAND-VS", "PLA Verde Sálvia")
                .variante("Terracota", "BAND-TC", "PLA Terracota")
                .produzir(1, 2)
                .criar();

        new Produto("Organizador de mesa", "89.90",
                "Organizador com duas divisórias encaixadas para canetas, papéis e celular.")
                .montagem(5, "4.00")
                .peca("Corpo", 1, 360, "140", "160", "100", "90")
                .peca("Divisória", 2, 30, "8", "95", "3", "80")
                .variante("Cinza", "ORG-MESA-CZ", "PLA Cinza", "PLA Cinza")
                .variante("Branco e preto", "ORG-MESA-BP", "PLA Branco", "PLA Preto")
                .produzir(0, 1)
                .criar();

        new Produto("Vaso canelado pequeno", "44.90",
                "Vaso canelado para suculentas, com pratinho encaixado.")
                .montagem(2, "3.00")
                .peca("Vaso", 1, 180, "60", "90", "90", "110")
                .peca("Prato", 1, 45, "15", "100", "100", "12")
                .variante("Terracota", "VASO-CAN-TC", "PLA Terracota", "PLA Terracota")
                .variante("Branco e verde sálvia", "VASO-CAN-BV", "PLA Branco", "PLA Verde Sálvia")
                .produzir(0, 3)
                .criar();
    }

    private void criarProdutosSobEncomenda() {
        new Produto("Plaquinha/chaveiro de pet com nome", "24.90",
                "Plaquinha de identificação com o nome do seu pet em relevo.")
                .sobEncomenda(3, "Confirmar nome e telefone com o cliente antes de imprimir.")
                .montagem(5, "1.00")
                .peca("Placa", 1, 35, "6", "60", "30", "4")
                .peca("Letras", 1, 25, "3", "55", "20", "2")
                .componente("Argola de chaveiro", "1", "0.80")
                .variante("Branco e preto", "PLACA-PET-BP", "PLA Branco", "PLA Preto")
                .variante("Rosa e branco", "PLACA-PET-RB", "PLA Rosa", "PLA Branco")
                .criar();

        new Produto("Abajur canelado", "159.90",
                "Abajur de mesa com cúpula canelada que espalha uma luz suave.")
                .sobEncomenda(5, "Testar a parte elétrica antes de embalar.")
                .montagem(25, "8.00")
                .peca("Cúpula", 1, 600, "180", "170", "170", "175")
                .peca("Base", 1, 240, "110", "130", "130", "60")
                .componente("Kit soquete E27 com fio e interruptor", "1", "18.00")
                .componente("Lâmpada LED 4 W", "1", "9.00")
                .variante("Branco", "ABAJUR-BR", "PLA Branco", "PLA Branco")
                .variante("Bege e marrom", "ABAJUR-BM", "PLA Bege", "PLA Marrom")
                .criar();

        new Produto("Pote de petiscos em osso", "69.90",
                "Pote para petiscos com tampa em formato de osso e o nome do pet.")
                .sobEncomenda(4, "Personalizar o nome do pet na tampa conforme o pedido.")
                .montagem(5, "4.00")
                .peca("Pote", 1, 270, "100", "140", "90", "90")
                .peca("Tampa em osso", 1, 90, "30", "140", "90", "15")
                .variante("Bege e marrom", "POTE-OSSO-BM", "PLA Bege", "PLA Marrom")
                .variante("Branco e cinza", "POTE-OSSO-BC", "PLA Branco", "PLA Cinza")
                .criar();

        new Produto("Comedouro personalizado", "119.90",
                "Suporte elevado para duas tigelas, com plaquinha do nome do pet.")
                .sobEncomenda(5, "Confirmar o nome do pet e o tamanho das tigelas.")
                .montagem(10, "6.00")
                .peca("Suporte", 1, 420, "160", "180", "120", "80")
                .peca("Placa do nome", 1, 30, "5", "80", "20", "3")
                .componente("Tigela de inox", "2", "12.00")
                .variante("Branco e preto", "COMED-BP", "PLA Branco", "PLA Preto")
                .variante("Terracota e bege", "COMED-TB", "PLA Terracota", "PLA Bege")
                .criar();
    }

    private void filamento(String nome, String cor, String precoKg) {
        filamento(nome, cor, precoKg, "3000");
    }

    private void filamento(String nome, String cor, String precoKg, String estoqueGramas) {
        Long id = filamentoService.criar(new FilamentoRequisicao(nome, "PLA", cor, new BigDecimal(precoKg),
                new BigDecimal(estoqueGramas), null)).id();
        filamentos.put(nome, id);
    }

    /** Monta um produto passo a passo e o grava pelos services ao chamar {@link #criar()}. */
    private final class Produto {

        private final String nome;
        private final String preco;
        private final String descricao;
        private Disponibilidade disponibilidade = Disponibilidade.EM_ESTOQUE;
        private Integer prazo;
        private String observacoes;
        private int montagemMin;
        private String embalagem = "0";
        private final List<PecaRequisicao> pecas = new ArrayList<>();
        private final List<ComponenteRequisicao> componentes = new ArrayList<>();
        private final List<String[]> variantes = new ArrayList<>();
        private final List<int[]> producoes = new ArrayList<>();

        Produto(String nome, String preco, String descricao) {
            this.nome = nome;
            this.preco = preco;
            this.descricao = descricao;
        }

        Produto sobEncomenda(int prazoDias, String observacoesPreparo) {
            this.disponibilidade = Disponibilidade.SOB_ENCOMENDA;
            this.prazo = prazoDias;
            this.observacoes = observacoesPreparo;
            return this;
        }

        Produto montagem(int minutos, String custoEmbalagem) {
            this.montagemMin = minutos;
            this.embalagem = custoEmbalagem;
            return this;
        }

        Produto peca(String nomePeca, int quantidade, int minutos, String gramas, String largura,
                     String profundidade, String altura) {
            pecas.add(new PecaRequisicao(nomePeca, quantidade, minutos, new BigDecimal(gramas),
                    new BigDecimal(largura), new BigDecimal(profundidade), new BigDecimal(altura)));
            return this;
        }

        Produto componente(String nomeComponente, String quantidade, String custoUnitario) {
            componentes.add(new ComponenteRequisicao(nomeComponente, new BigDecimal(quantidade),
                    new BigDecimal(custoUnitario)));
            return this;
        }

        /** Filamentos na mesma ordem das peças. */
        Produto variante(String nomeVariante, String sku, String... filamentosDasPecas) {
            String[] dados = new String[filamentosDasPecas.length + 2];
            dados[0] = nomeVariante;
            dados[1] = sku;
            System.arraycopy(filamentosDasPecas, 0, dados, 2, filamentosDasPecas.length);
            variantes.add(dados);
            return this;
        }

        /** Registra produção (estoque de peças prontas) da variante de índice informado. */
        Produto produzir(int indiceVariante, int quantidade) {
            producoes.add(new int[]{indiceVariante, quantidade});
            return this;
        }

        void criar() {
            // Embalagem fictícia: peso das peças + 150 g de caixa; medidas da maior peça + 2 cm de folga.
            int peso = 150 + pecas.stream().mapToInt(p -> p.gramas().intValue() * p.quantidade()).sum();
            BigDecimal comprimento = maiorMedidaCm(PecaRequisicao::larguraMm);
            BigDecimal largura = maiorMedidaCm(PecaRequisicao::profundidadeMm);
            BigDecimal altura = maiorMedidaCm(PecaRequisicao::alturaMm);
            ProdutoAdminResposta produto = produtoService.criar(new ProdutoRequisicao(nome, null, descricao,
                    new BigDecimal(preco), disponibilidade, prazo, observacoes, montagemMin,
                    new BigDecimal(embalagem), peso, comprimento, largura, altura, OrigemModelo.PROPRIO, null, null, null));
            Long id = produto.id();

            for (PecaRequisicao peca : pecas) {
                produto = composicaoService.adicionarPeca(id, peca);
            }
            for (ComponenteRequisicao componente : componentes) {
                produto = composicaoService.adicionarComponente(id, componente);
            }
            List<Long> pecaIds = produto.pecas().stream().map(ProdutoAdminResposta.PecaResposta::id).toList();
            for (String[] dados : variantes) {
                List<VarianteRequisicao.FilamentoDaPeca> itens = new ArrayList<>();
                for (int i = 0; i < pecaIds.size(); i++) {
                    itens.add(new VarianteRequisicao.FilamentoDaPeca(pecaIds.get(i), filamentos.get(dados[i + 2])));
                }
                produto = varianteService.criar(id, new VarianteRequisicao(dados[0], dados[1], itens));
            }
            for (int[] producao : producoes) {
                producaoService.registrar(produto.variantes().get(producao[0]).id(), producao[1]);
            }
        }

        /** A maior medida das peças nesse eixo, em cm, + 2 cm de folga da embalagem. */
        private BigDecimal maiorMedidaCm(Function<PecaRequisicao, BigDecimal> eixo) {
            BigDecimal maiorMm = pecas.stream().map(eixo).max(BigDecimal::compareTo).orElse(BigDecimal.valueOf(80));
            return maiorMm.movePointLeft(1).add(BigDecimal.valueOf(2)).setScale(1, RoundingMode.HALF_UP);
        }
    }
}
