package br.com.loja.service;

import br.com.loja.dto.EstoqueSkuResposta;
import br.com.loja.model.Configuracao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.repository.PedidoRepository;
import br.com.loja.repository.VarianteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Estoque por SKU para conferir entre os canais, e as regras do estoque que vai para eles. */
@Service
public class EstoqueService {

    private final VarianteRepository varianteRepository;
    private final PedidoRepository pedidoRepository;
    private final ConfiguracaoService configuracaoService;

    public EstoqueService(VarianteRepository varianteRepository, PedidoRepository pedidoRepository,
                          ConfiguracaoService configuracaoService) {
        this.varianteRepository = varianteRepository;
        this.pedidoRepository = pedidoRepository;
        this.configuracaoService = configuracaoService;
    }

    /**
     * @param status opcional: só produtos neste status
     * @param busca  opcional: procura no SKU, no nome da variante e no nome do produto
     */
    @Transactional(readOnly = true)
    public List<EstoqueSkuResposta> listar(StatusProduto status, String busca) {
        Configuracao configuracao = configuracaoService.atual();
        String termo = busca == null || busca.isBlank() ? null
                : "%" + escaparLike(busca.trim().toLowerCase(Locale.ROOT)) + "%";

        Map<Long, Integer> reservado = new HashMap<>();
        for (Object[] linha : pedidoRepository.reservadoPorVariante()) {
            reservado.put((Long) linha[0], ((Number) linha[1]).intValue());
        }

        return varianteRepository.listarEstoque(status, termo).stream()
                .map(v -> {
                    Produto p = v.getProduto();
                    int reservadas = reservado.getOrDefault(v.getId(), 0);
                    return new EstoqueSkuResposta(v.getSku(), p.getId(), p.getNome(), v.getNome(), p.getStatus(),
                            p.getDisponibilidade(), v.getEstoque(), reservadas, v.getEstoque() + reservadas,
                            estoqueNosCanais(v, configuracao), diasDePreparo(p, configuracao));
                })
                .toList();
    }

    /**
     * Estoque informado aos canais. Sob encomenda não há peça pronta, mas os marketplaces só vendem com
     * estoque acima de zero: vai o número fixo das Configurações.
     */
    static int estoqueNosCanais(Variante variante, Configuracao configuracao) {
        return variante.getProduto().getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA
                ? configuracao.getEstoqueCanaisSobEncomenda()
                : variante.getEstoque();
    }

    /** Dias úteis até postar: prazo de produção (sob encomenda) ou preparo da pronta entrega. */
    static int diasDePreparo(Produto produto, Configuracao configuracao) {
        return produto.getDisponibilidade() == Disponibilidade.SOB_ENCOMENDA
                ? produto.getPrazoProducaoDias()
                : configuracao.getPreparoProntaEntregaDias();
    }

    /** "%" e "_" digitados na busca são procurados literalmente, e não como curingas do LIKE. */
    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
