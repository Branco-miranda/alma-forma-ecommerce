package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.dto.CarrinhoRequisicao;
import br.com.loja.dto.CarrinhoResposta;
import br.com.loja.dto.CarrinhoResposta.ItemConferido;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.repository.VarianteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Confere o carrinho do navegador: o navegador manda só SKU e quantidade; preço, disponibilidade e
 * total saem do banco. Assim, alterar o carrinho no navegador nunca muda o preço cobrado.
 */
@Service
public class CarrinhoService {

    private final VarianteRepository varianteRepository;
    private final ArmazenamentoImagens armazenamento;

    public CarrinhoService(VarianteRepository varianteRepository, ArmazenamentoImagens armazenamento) {
        this.varianteRepository = varianteRepository;
        this.armazenamento = armazenamento;
    }

    @Transactional(readOnly = true)
    public CarrinhoResposta conferir(CarrinhoRequisicao requisicao) {
        // O mesmo SKU repetido vira um item só, somando as quantidades (limitado a 99).
        Map<String, Integer> quantidades = new LinkedHashMap<>();
        for (CarrinhoRequisicao.Item item : requisicao.itens()) {
            quantidades.merge(item.sku().trim(), item.quantidade(), (a, b) -> Math.min(a + b, 99));
        }

        List<ItemConferido> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int quantidadeItens = 0;
        boolean todosDisponiveis = true;
        for (Map.Entry<String, Integer> entrada : quantidades.entrySet()) {
            ItemConferido item = conferirItem(entrada.getKey(), entrada.getValue());
            itens.add(item);
            if (item.disponivel()) {
                total = total.add(item.subtotal());
                quantidadeItens += item.quantidade();
            } else {
                todosDisponiveis = false;
            }
        }
        return new CarrinhoResposta(itens, total, quantidadeItens, !itens.isEmpty() && todosDisponiveis);
    }

    private ItemConferido conferirItem(String sku, int quantidade) {
        Optional<Variante> encontrada = varianteRepository.findBySku(sku)
                .filter(v -> v.getProduto().getStatus() == StatusProduto.PUBLICADO);
        if (encontrada.isEmpty()) {
            // Mesma resposta para SKU inexistente e produto em rascunho: não revela o que não está à venda.
            return new ItemConferido(sku, null, null, null, null, null, quantidade, null, null, null, false,
                    "Este produto não está mais disponível.");
        }

        Variante variante = encontrada.get();
        Produto produto = variante.getProduto();
        BigDecimal preco = produto.getPrecoVenda();
        String imagem = produto.getImagemPrincipal().map(img -> armazenamento.urlPublica(img.getChave())).orElse(null);
        boolean sobEncomenda = produto.getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA;

        String mensagem = null;
        if (!sobEncomenda && variante.getEstoque() == 0) {
            mensagem = "Esgotado no momento.";
        } else if (!sobEncomenda && quantidade > variante.getEstoque()) {
            // Não diz quantas peças existem: o estoque exato não é público.
            mensagem = "Não temos essa quantidade a pronta entrega. Diminua a quantidade.";
        }

        return new ItemConferido(sku, produto.getSlug(), produto.getNome(), variante.getNome(), imagem, preco,
                quantidade, preco.multiply(BigDecimal.valueOf(quantidade)), produto.getDisponibilidade(),
                sobEncomenda ? produto.getPrazoProducaoDias() : null, mensagem == null, mensagem);
    }
}
