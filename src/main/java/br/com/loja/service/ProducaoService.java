package br.com.loja.service;

import br.com.loja.dto.FaltaFilamento;
import br.com.loja.dto.ProducaoResposta;
import br.com.loja.model.Filamento;
import br.com.loja.model.Peca;
import br.com.loja.model.Produto;
import br.com.loja.model.Variante;
import br.com.loja.service.excecao.FilamentoInsuficienteException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registro de produção: N unidades de uma variante ficaram prontas. Numa única transação:
 * soma o estoque da variante e desconta os gramas de cada filamento usado. Se faltar qualquer
 * filamento, nada é alterado.
 */
@Service
public class ProducaoService {

    private final VarianteService varianteService;
    private final EntityManager entityManager;

    public ProducaoService(VarianteService varianteService, EntityManager entityManager) {
        this.varianteService = varianteService;
        this.entityManager = entityManager;
    }

    @Transactional
    public ProducaoResposta registrar(Long varianteId, int quantidade) {
        Variante variante = varianteService.buscarEntidade(varianteId);
        Produto produto = variante.getProduto();
        if (produto.getPecas().isEmpty()) {
            throw new RegraDeNegocioException("O produto não tem peças cadastradas; não há o que produzir.");
        }

        Map<Filamento, BigDecimal> necessario = calcularNecessario(produto, variante, quantidade);

        // Trava as linhas dos filamentos (SELECT ... FOR UPDATE) e relê o estoque atual: duas produções
        // ao mesmo tempo não conseguem gastar o mesmo filamento duas vezes. A ordem por ID evita deadlock.
        List<Filamento> filamentos = new ArrayList<>(necessario.keySet());
        filamentos.sort(Comparator.comparing(Filamento::getId));
        for (Filamento filamento : filamentos) {
            entityManager.refresh(filamento, LockModeType.PESSIMISTIC_WRITE);
        }

        List<FaltaFilamento> faltas = filamentos.stream()
                .filter(f -> f.getEstoqueGramas().compareTo(necessario.get(f)) < 0)
                .map(f -> new FaltaFilamento(f.getId(), f.getNome(), necessario.get(f), f.getEstoqueGramas()))
                .toList();
        if (!faltas.isEmpty()) {
            throw new FilamentoInsuficienteException(faltas);
        }

        List<ProducaoResposta.Consumo> consumo = new ArrayList<>();
        for (Filamento filamento : filamentos) {
            BigDecimal gramas = necessario.get(filamento);
            filamento.consumir(gramas);
            consumo.add(new ProducaoResposta.Consumo(filamento.getId(), filamento.getNome(), gramas,
                    filamento.getEstoqueGramas()));
        }
        variante.adicionarEstoque(quantidade);
        entityManager.flush();

        return new ProducaoResposta(variante.getId(), variante.getSku(), quantidade, variante.getEstoque(), consumo);
    }

    /** Gramas por filamento: Σ gramas da peça × quantidade da peça × unidades produzidas. */
    private static Map<Filamento, BigDecimal> calcularNecessario(Produto produto, Variante variante, int quantidade) {
        Map<Filamento, BigDecimal> necessario = new LinkedHashMap<>();
        for (Peca peca : produto.getPecas()) {
            Filamento filamento = variante.filamentoDa(peca).orElseThrow(() -> new RegraDeNegocioException(
                    "A variante \"" + variante.getNome() + "\" não tem filamento definido para a peça \""
                            + peca.getNome() + "\"."));
            BigDecimal gramas = peca.getGramas()
                    .multiply(BigDecimal.valueOf(peca.getQuantidade()))
                    .multiply(BigDecimal.valueOf(quantidade));
            necessario.merge(filamento, gramas, BigDecimal::add);
        }
        return necessario;
    }
}
