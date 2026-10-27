package br.com.loja.service;

import br.com.loja.cep.CepIndisponivelException;
import br.com.loja.cep.ConsultaCep;
import br.com.loja.config.PedidosProperties;
import br.com.loja.dto.CarrinhoRequisicao;
import br.com.loja.dto.CarrinhoResposta;
import br.com.loja.dto.PedidoCriadoResposta;
import br.com.loja.dto.PedidoRequisicao;
import br.com.loja.dto.ResumoCheckoutResposta;
import br.com.loja.model.Configuracao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.Endereco;
import br.com.loja.model.EtapaFunil;
import br.com.loja.model.Pedido;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusPedido;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.repository.PedidoRepository;
import br.com.loja.repository.VarianteRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.LimiteExcedidoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Checkout como convidado. Preço, frete, total e disponibilidade são SEMPRE calculados aqui, a partir
 * do banco; o navegador só informa SKU, quantidade, contato e endereço.
 */
@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);
    private static final String MENSAGEM =
            "Pedido recebido! Vamos enviar os dados para pagamento. Guarde o link para acompanhar.";

    private final SecureRandom aleatorio = new SecureRandom();

    private final CarrinhoService carrinhoService;
    private final ConfiguracaoService configuracaoService;
    private final VarianteRepository varianteRepository;
    private final PedidoRepository pedidoRepository;
    private final ConsultaCep consultaCep;
    private final LimitadorPorIp limitadorPorIp;
    private final PedidosProperties propriedades;
    private final FunilService funilService;

    public CheckoutService(CarrinhoService carrinhoService, ConfiguracaoService configuracaoService,
                           VarianteRepository varianteRepository, PedidoRepository pedidoRepository,
                           ConsultaCep consultaCep, LimitadorPorIp limitadorPorIp, PedidosProperties propriedades,
                           FunilService funilService) {
        this.carrinhoService = carrinhoService;
        this.configuracaoService = configuracaoService;
        this.varianteRepository = varianteRepository;
        this.pedidoRepository = pedidoRepository;
        this.consultaCep = consultaCep;
        this.limitadorPorIp = limitadorPorIp;
        this.propriedades = propriedades;
        this.funilService = funilService;
    }

    /** Resumo para a tela de checkout: itens conferidos, frete, total e data estimada de entrega. */
    @Transactional(readOnly = true)
    public ResumoCheckoutResposta resumo(List<CarrinhoRequisicao.Item> itens) {
        CarrinhoResposta carrinho = carrinhoService.conferir(new CarrinhoRequisicao(itens));
        Configuracao config = configuracaoService.atual();
        int producao = carrinho.itens().stream()
                .filter(CarrinhoResposta.ItemConferido::disponivel)
                .mapToInt(i -> prazoDeProducao(i.disponibilidade(), i.prazoProducaoDias(), config))
                .max().orElse(0);
        int prazoTotal = producao + config.getFretePrazoDias();
        boolean temItens = carrinho.quantidadeItens() > 0;
        BigDecimal frete = temItens ? config.getFreteValor() : BigDecimal.ZERO;
        return new ResumoCheckoutResposta(carrinho.itens(), carrinho.total(), frete, config.getFretePrazoDias(), producao,
                prazoTotal, DiasUteis.somar(EncomendaService.hoje(), prazoTotal), carrinho.total().add(frete),
                carrinho.podeFinalizar());
    }

    /**
     * Cria o pedido e reserva o estoque NA MESMA TRANSAÇÃO: se faltar peça de qualquer item, nada é
     * gravado e nenhuma reserva fica presa.
     */
    @Transactional
    public PedidoCriadoResposta criar(PedidoRequisicao r, String ip) {
        Configuracao config = configuracaoService.atual();
        // Robô: finge sucesso (para não aprender a contornar), mas não grava nem reserva nada.
        if (r.website() != null && !r.website().isBlank()) {
            log.info("Pedido descartado: campo isca preenchido (provável robô).");
            return new PedidoCriadoResposta(gerarToken(), StatusPedido.AGUARDANDO_PAGAMENTO, BigDecimal.ZERO,
                    Instant.now().plus(Duration.ofMinutes(config.getExpiracaoReservaMinutos())), EncomendaService.hoje(), MENSAGEM);
        }

        String chaveIp = "pedido:" + ip;
        if (!limitadorPorIp.permitido(chaveIp, propriedades.limitePorIpHora())) {
            throw new LimiteExcedidoException("Muitos pedidos a partir desta conexão. Tente de novo mais tarde.");
        }
        String email = r.cliente().email().trim().toLowerCase(Locale.ROOT);
        if (pedidoRepository.countByClienteEmailAndCriadoEmAfter(email, Instant.now().minus(Duration.ofDays(1)))
                >= propriedades.limitePorEmailDia()) {
            throw new LimiteExcedidoException("Este e-mail já fez muitos pedidos nas últimas 24 horas. Fale conosco pelo WhatsApp.");
        }

        Pedido pedido = new Pedido(gerarToken(), r.cliente().nome().trim(), email, r.cliente().whatsapp().trim(),
                endereco(r.endereco()), Instant.now().plus(Duration.ofMinutes(config.getExpiracaoReservaMinutos())));

        int producao = 0;
        for (Map.Entry<String, Integer> item : agruparPorSku(r.itens()).entrySet()) {
            Variante variante = varianteRepository.findBySku(item.getKey())
                    .filter(v -> v.getProduto().getStatus() == StatusProduto.PUBLICADO)
                    .orElseThrow(() -> new ConflitoException(
                            "Um dos produtos do carrinho não está mais disponível. Atualize o carrinho."));
            Produto produto = variante.getProduto();
            int quantidade = item.getValue();
            int reservado = 0;
            if (produto.getDisponibilidade() == Disponibilidade.EM_ESTOQUE) {
                // Desconta só se houver o suficiente (UPDATE atômico). Se não houver, a exceção desfaz
                // também as reservas dos itens anteriores deste pedido.
                if (varianteRepository.reservar(variante.getId(), quantidade) == 0) {
                    throw new ConflitoException("Não temos peças prontas suficientes de \"" + produto.getNome() + " – "
                            + variante.getNome() + "\". Atualize o carrinho.");
                }
                reservado = quantidade;
            }
            pedido.adicionarItem(variante, quantidade, reservado);
            producao = Math.max(producao, prazoDeProducao(produto.getDisponibilidade(), produto.getPrazoProducaoDias(), config));
        }

        int prazoTotal = producao + config.getFretePrazoDias();
        pedido.definirEntrega(config.getFreteValor(), config.getFretePrazoDias(), producao,
                DiasUteis.somar(EncomendaService.hoje(), prazoTotal));
        pedidoRepository.save(pedido);

        Transacoes.aposCommit(() -> {
            limitadorPorIp.registrar(chaveIp);
            funilService.registrar(EtapaFunil.PEDIDO_CRIADO);
        });
        return new PedidoCriadoResposta(pedido.getToken(), pedido.getStatus(), pedido.getTotal(), pedido.getPagarAte(),
                pedido.getDataEstimadaEntrega(), MENSAGEM);
    }

    /** Pronta entrega: dias de preparo (configuração). Sob encomenda: prazo de produção do produto. */
    private static int prazoDeProducao(Disponibilidade disponibilidade, Integer prazoProduto, Configuracao config) {
        if (disponibilidade == Disponibilidade.SOB_ENCOMENDA) {
            return prazoProduto == null ? 0 : prazoProduto;
        }
        return config.getPreparoProntaEntregaDias();
    }

    /**
     * Confere o CEP no serviço de CEP: cidade e estado oficiais substituem os digitados. Se o serviço
     * estiver fora do ar, vale o que o cliente digitou (o checkout não pode parar por isso).
     */
    private Endereco endereco(PedidoRequisicao.EnderecoEntrega e) {
        String cep = e.cep().replaceAll("\\D", "");
        String cidade = e.cidade().trim();
        String uf = e.uf().trim().toUpperCase(Locale.ROOT);
        String logradouro = e.logradouro().trim();
        String bairro = e.bairro().trim();
        try {
            Optional<ConsultaCep.EnderecoCep> oficial = consultaCep.consultar(cep);
            if (oficial.isEmpty()) {
                throw new CampoInvalidoException("endereco.cep", "CEP não encontrado. Confira os números.");
            }
            cidade = oficial.get().cidade();
            uf = oficial.get().uf();
        } catch (CepIndisponivelException indisponivel) {
            log.warn("Consulta de CEP indisponível; usando cidade e estado digitados.");
        }
        return new Endereco(cep, logradouro, e.numero().trim(), ProdutoService.limpar(e.complemento()), bairro, cidade, uf);
    }

    /** O mesmo SKU repetido vira um item só (até 99 unidades). */
    private static Map<String, Integer> agruparPorSku(List<CarrinhoRequisicao.Item> itens) {
        Map<String, Integer> agrupados = new LinkedHashMap<>();
        for (CarrinhoRequisicao.Item item : itens) {
            agrupados.merge(item.sku().trim(), item.quantidade(), (a, b) -> Math.min(a + b, 99));
        }
        return agrupados;
    }

    private String gerarToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
