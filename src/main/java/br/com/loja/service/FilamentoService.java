package br.com.loja.service;

import br.com.loja.dto.FilamentoRequisicao;
import br.com.loja.dto.FilamentoResposta;
import br.com.loja.model.Filamento;
import br.com.loja.repository.FilamentoRepository;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Cadastro de filamentos: preço por kg (custo do material) e estoque em gramas (produção). */
@Service
public class FilamentoService {

    private final FilamentoRepository repository;

    public FilamentoService(FilamentoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<FilamentoResposta> listar() {
        return repository.findAllByOrderByNomeAsc().stream().map(FilamentoResposta::de).toList();
    }

    @Transactional(readOnly = true)
    public FilamentoResposta buscar(Long id) {
        return FilamentoResposta.de(buscarEntidade(id));
    }

    @Transactional
    public FilamentoResposta criar(FilamentoRequisicao r) {
        String nome = r.nome().trim();
        if (repository.existsByNomeIgnoreCase(nome)) {
            throw new ConflitoException("Já existe um filamento chamado \"" + nome + "\".");
        }
        Filamento filamento = new Filamento(nome, r.material().trim(), r.cor().trim(), r.precoKg(), r.estoqueGramas());
        filamento.setEstoqueMinimoGramas(estoqueMinimo(r));
        return FilamentoResposta.de(repository.save(filamento));
    }

    @Transactional
    public FilamentoResposta atualizar(Long id, FilamentoRequisicao r) {
        Filamento filamento = buscarEntidade(id);
        String nome = r.nome().trim();
        if (repository.existsByNomeIgnoreCaseAndIdNot(nome, id)) {
            throw new ConflitoException("Já existe um filamento chamado \"" + nome + "\".");
        }
        filamento.atualizar(nome, r.material().trim(), r.cor().trim(), r.precoKg(), r.estoqueGramas());
        filamento.setEstoqueMinimoGramas(estoqueMinimo(r));
        return FilamentoResposta.de(filamento);
    }

    @Transactional
    public void excluir(Long id) {
        Filamento filamento = buscarEntidade(id);
        if (repository.estaEmUso(id) || repository.estaEmEstimativa(id)) {
            throw new ConflitoException("O filamento \"" + filamento.getNome()
                    + "\" é usado em alguma variante ou estimativa de encomenda. Troque-o antes de excluir.");
        }
        repository.delete(filamento);
    }

    private static BigDecimal estoqueMinimo(FilamentoRequisicao r) {
        return r.estoqueMinimoGramas() == null ? Filamento.PADRAO_ESTOQUE_MINIMO : r.estoqueMinimoGramas();
    }

    Filamento buscarEntidade(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Filamento " + id + " não encontrado."));
    }
}
