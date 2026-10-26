package br.com.loja.config;

import br.com.loja.TesteDeIntegracao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.service.ComposicaoProdutoService;
import br.com.loja.service.FilamentoService;
import br.com.loja.service.ProducaoService;
import br.com.loja.service.ProdutoService;
import br.com.loja.service.VarianteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O seed só existe no perfil "dev"; aqui ele é executado manualmente, com os services reais, para
 * garantir que os 10 produtos passam por todas as validações.
 */
class DadosDeDesenvolvimentoTest extends TesteDeIntegracao {

    @Autowired
    private ApplicationContext contexto;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private FilamentoService filamentoService;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private ComposicaoProdutoService composicaoService;

    @Autowired
    private VarianteService varianteService;

    @Autowired
    private ProducaoService producaoService;

    @Test
    void naoRodaForaDoPerfilDev() {
        assertThat(contexto.getBeansOfType(DadosDeDesenvolvimento.class)).isEmpty();
    }

    @Test
    @Transactional
    void criaDezProdutosEmRascunhoComVariantes() throws Exception {
        DadosDeDesenvolvimento seed = new DadosDeDesenvolvimento(produtoRepository, filamentoService, produtoService,
                composicaoService, varianteService, producaoService);
        seed.run(null);

        List<Produto> produtos = produtoRepository.findAll();
        assertThat(produtos).hasSize(10);
        assertThat(produtos).allMatch(p -> p.getStatus() == StatusProduto.RASCUNHO);
        assertThat(produtos).allMatch(p -> !p.getVariantes().isEmpty() && p.getVariantes().size() <= 3);
        assertThat(produtos).filteredOn(p -> p.getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA)
                .hasSize(4)
                .allMatch(p -> p.getPrazoProducaoDias() != null && p.getObservacoesPreparo() != null);
        assertThat(produtos).filteredOn(p -> p.getDisponibilidade() == Disponibilidade.EM_ESTOQUE).hasSize(6)
                .allMatch(p -> p.getVariantes().stream().anyMatch(v -> v.getEstoque() > 0));

        // Rodar de novo não duplica nada.
        seed.run(null);
        assertThat(produtoRepository.count()).isEqualTo(10);
    }
}
