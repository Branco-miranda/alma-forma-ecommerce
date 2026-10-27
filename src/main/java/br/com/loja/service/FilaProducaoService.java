package br.com.loja.service;

import br.com.loja.dto.FilaResposta;
import br.com.loja.dto.ItemFilaRequisicao;
import br.com.loja.model.Encomenda;
import br.com.loja.model.EstimativaCusto;
import br.com.loja.model.ItemFila;
import br.com.loja.model.Pedido;
import br.com.loja.model.Produto;
import br.com.loja.model.Variante;
import br.com.loja.repository.ItemFilaRepository;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Fila de produção: o que imprimir, em que ordem, e quanto tempo deve levar. */
@Service
public class FilaProducaoService {

    private final ItemFilaRepository repository;
    private final VarianteService varianteService;

    public FilaProducaoService(ItemFilaRepository repository, VarianteService varianteService) {
        this.repository = repository;
        this.varianteService = varianteService;
    }

    @Transactional(readOnly = true)
    public FilaResposta listar() {
        return montarResposta(repository.findAllByOrderByPosicaoAscIdAsc());
    }

    /** O item novo entra no fim da fila. */
    @Transactional
    public FilaResposta adicionar(ItemFilaRequisicao r) {
        Variante variante = varianteService.buscarEntidade(r.varianteId());
        List<ItemFila> itens = repository.findAllByOrderByPosicaoAscIdAsc();
        int proximaPosicao = itens.stream().mapToInt(ItemFila::getPosicao).max().orElse(-1) + 1;
        repository.save(new ItemFila(variante, r.quantidade(), r.origem(), proximaPosicao));
        return montarResposta(repository.findAllByOrderByPosicaoAscIdAsc());
    }

    /** Recebe os IDs de todos os itens na nova ordem. */
    @Transactional
    public FilaResposta reordenar(List<Long> itemIds) {
        List<ItemFila> itens = repository.findAllByOrderByPosicaoAscIdAsc();
        Set<Long> idsAtuais = itens.stream().map(ItemFila::getId).collect(Collectors.toSet());
        if (itemIds.size() != idsAtuais.size() || !idsAtuais.equals(new HashSet<>(itemIds))) {
            throw new RegraDeNegocioException("Informe os IDs de todos os itens da fila, cada um uma única vez.");
        }
        Map<Long, ItemFila> porId = itens.stream().collect(Collectors.toMap(ItemFila::getId, Function.identity()));
        for (int i = 0; i < itemIds.size(); i++) {
            porId.get(itemIds.get(i)).setPosicao(i);
        }
        repository.flush();
        return montarResposta(repository.findAllByOrderByPosicaoAscIdAsc());
    }

    @Transactional
    public FilaResposta remover(Long itemId) {
        ItemFila item = repository.findById(itemId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Item " + itemId + " não encontrado na fila."));
        repository.delete(item);
        repository.flush();
        // Renumera para a fila continuar 0, 1, 2... sem buracos.
        List<ItemFila> restantes = repository.findAllByOrderByPosicaoAscIdAsc();
        for (int i = 0; i < restantes.size(); i++) {
            restantes.get(i).setPosicao(i);
        }
        return montarResposta(restantes);
    }

    private static FilaResposta montarResposta(List<ItemFila> itens) {
        List<FilaResposta.Item> respostas = itens.stream().map(FilaProducaoService::paraItem).toList();
        int impressao = respostas.stream().mapToInt(FilaResposta.Item::tempoImpressaoMin).sum();
        int montagem = respostas.stream().mapToInt(FilaResposta.Item::tempoMontagemMin).sum();
        return new FilaResposta(respostas, impressao, montagem, impressao + montagem);
    }

    /** Encomenda com sinal pago entra no fim da fila (uma única vez). */
    @Transactional
    public void adicionarEncomenda(Encomenda encomenda) {
        if (repository.findByEncomendaId(encomenda.getId()).isPresent()) {
            return;
        }
        int proximaPosicao = repository.findAllByOrderByPosicaoAscIdAsc().stream()
                .mapToInt(ItemFila::getPosicao).max().orElse(-1) + 1;
        repository.save(ItemFila.paraEncomenda(encomenda, proximaPosicao));
    }

    /** Item sob encomenda de pedido pago entra no fim da fila, com origem PEDIDO. */
    @Transactional
    public void adicionarDoPedido(Pedido pedido, Variante variante, int quantidade) {
        int proximaPosicao = repository.findAllByOrderByPosicaoAscIdAsc().stream()
                .mapToInt(ItemFila::getPosicao).max().orElse(-1) + 1;
        repository.save(ItemFila.paraPedido(pedido, variante, quantidade, proximaPosicao));
    }

    /** Tira da fila os itens do pedido (pedido pronto para envio ou cancelado) e renumera a fila. */
    @Transactional
    public void removerDoPedido(Long pedidoId) {
        List<ItemFila> doPedido = repository.findByPedidoId(pedidoId);
        if (doPedido.isEmpty()) {
            return;
        }
        repository.deleteAll(doPedido);
        repository.flush();
        List<ItemFila> restantes = repository.findAllByOrderByPosicaoAscIdAsc();
        for (int i = 0; i < restantes.size(); i++) {
            restantes.get(i).setPosicao(i);
        }
    }

    /** Tira a encomenda da fila, se estiver lá (encomenda pronta ou cancelada). */
    @Transactional
    public void removerEncomenda(Long encomendaId) {
        repository.findByEncomendaId(encomendaId).ifPresent(item -> remover(item.getId()));
    }

    private static FilaResposta.Item paraItem(ItemFila item) {
        if (item.getEncomenda() != null) {
            return paraItemDeEncomenda(item, item.getEncomenda());
        }
        Variante variante = item.getVariante();
        Produto produto = variante.getProduto();
        int impressao = produto.getTempoImpressaoTotalMin() * item.getQuantidade();
        int montagem = produto.getTempoMontagemMin() * item.getQuantidade();
        Long pedidoId = item.getPedido() == null ? null : item.getPedido().getId();
        return new FilaResposta.Item(item.getId(), item.getPosicao(), variante.getId(), variante.getSku(),
                produto.getNome(), variante.getNome(), null, pedidoId, pedidoId == null ? null : "Pedido #" + pedidoId,
                item.getQuantidade(), item.getOrigem(), impressao, montagem, impressao + montagem);
    }

    private static FilaResposta.Item paraItemDeEncomenda(ItemFila item, Encomenda encomenda) {
        int impressao = encomenda.getEstimativa().map(EstimativaCusto::getTempoImpressaoMin).orElse(0);
        int montagem = encomenda.getEstimativa().map(EstimativaCusto::getTempoMontagemMin).orElse(0);
        String descricao = encomenda.getDescricao().length() > 80
                ? encomenda.getDescricao().substring(0, 80) + "…" : encomenda.getDescricao();
        return new FilaResposta.Item(item.getId(), item.getPosicao(), null, null,
                "Encomenda #" + encomenda.getId() + " – " + encomenda.getClienteNome(), null, encomenda.getId(),
                null, descricao, item.getQuantidade(), item.getOrigem(), impressao, montagem, impressao + montagem);
    }
}
