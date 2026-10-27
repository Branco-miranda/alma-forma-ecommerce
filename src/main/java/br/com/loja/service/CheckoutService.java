package br.com.loja.service;

import br.com.loja.cep.CepIndisponivelException;
import br.com.loja.cep.ConsultaCep;
import br.com.loja.config.PedidosProperties;
import br.com.loja.dto.CarrinhoRequisicao;
import br.com.loja.dto.CarrinhoResposta;
import br.com.loja.dto.PedidoCriadoResposta;
import br.com.loja.dto.PedidoRequisicao;
import br.com.loja.dto.ResumoCheckoutResposta;
import br.com.loja.frete.Pacote;
import br.com.loja.model.Configuracao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.Endereco;
import br.com.loja.model.EtapaFunil;
import br.com.loja.model.Pedido;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusPedido;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.pagamento.GatewayPagamento;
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
    private static final String MENSAGEM = "Pedido recebido! Guarde o link para acompanhar.";

    private final SecureRandom aleatorio = new SecureRandom();

    private final CarrinhoService carrinhoService;
    private final ConfiguracaoService configuracaoService;
    private final VarianteRepository varianteRepository;
    private final PedidoRepository pedidoRepository;
    private final ConsultaCep consultaCep;
    private final LimitadorPorIp limitadorPorIp;
    private final PedidosProperties propriedades;
    private final FunilService funilService;
    private final FreteService freteService;
    private final GatewayPagamento gateway;

    public CheckoutService(CarrinhoService carrinhoService, ConfiguracaoService configuracaoService,
                           VarianteRepository varianteRepository, PedidoRepository pedidoRepository,
                           ConsultaCep consultaCep, LimitadorPorIp limitadorPorIp, PedidosProperties propriedades,
                           FunilService funilService, FreteService freteService, GatewayPagamento gateway) {
        this.carrinhoService = carrinhoService;
        this.configuracaoService = configuracaoService;
        this.varianteRepository = varianteRepository;
        this.pedidoRepository = pedidoRepository;
        this.consultaCep = consultaCep;
        this.limitadorPorIp = limitadorPorIp;
        this.propriedades = propriedades;
        this.funilService = funilService;
        this.freteService = freteService;
        this.gateway = gateway;
    }

    /**
     * Resumo para a tela de checkout: itens conferidos, valor dos produtos e prazo de produção. O frete
     * depende do CEP e vem de POST /api/frete/cotar.
     */
    @Transactional(readOnly = true)
    public ResumoCheckoutResposta resumo(List<CarrinhoRequisicao.Item> itens) {
        CarrinhoResposta carrinho = carrinhoService.conferir(new CarrinhoRequisicao(itens));
        Configuracao config = configuracaoService.atual();
        int producao = carrinho.itens().stream()
                .filter(CarrinhoResposta.ItemConferido::disponivel)
                .mapToInt(i -> FreteService.prazoDeProducao(i.disponibilidade(), i.prazoProducaoDias(), config))
                .max().orElse(0);
        return new ResumoCheckoutResposta(carrinho.itens(), carrinho.total(), producao,
                config.isFreteGratisAtivo() ? config.getFreteGratisAcima() : null, carrinho.podeFinalizar(),
                gateway.configurado(), config.getParcelasMaximas());
    }

    /**
     * Cria o pedido e reserva o estoque NA MESMA TRANSAÇÃO: se faltar peça de qualquer item, nada é
     * gravado e nenhuma reserva fica presa. O frete é recalculado aqui (antes de reservar, para não
     * segurar linhas travadas durante a consulta à transportadora).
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

        Endereco endereco = endereco(r.endereco());
        FreteService.FreteEscolhido frete = freteService.escolher(endereco.getCep(), r.itens(), r.freteOpcao().trim());
        Pedido pedido = new Pedido(gerarToken(), r.cliente().nome().trim(), email, r.cliente().whatsapp().trim(),
                endereco, Instant.now().plus(Duration.ofMinutes(config.getExpiracaoReservaMinutos())));

        int producao = 0;
        for (Map.Entry<String, Integer> item : FreteService.agruparPorSku(r.itens()).entrySet()) {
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
            producao = Math.max(producao, FreteService.prazoDeProducao(produto.getDisponibilidade(),
                    produto.getPrazoProducaoDias(), config));
        }

        Pacote pacote = frete.pacote();
        pedido.registrarFrete(frete.servico(), frete.codigo(), frete.origem(), frete.gratis(), pacote.pesoGramas(),
                pacote.comprimentoCm(), pacote.larguraCm(), pacote.alturaCm());
        pedido.definirEntrega(frete.valor(), frete.prazoDias(), producao,
                DiasUteis.somar(EncomendaService.hoje(), producao + frete.prazoDias()));
        pedidoRepository.save(pedido);

        Transacoes.aposCommit(() -> {
            limitadorPorIp.registrar(chaveIp);
            funilService.registrar(EtapaFunil.PEDIDO_CRIADO);
        });
        return new PedidoCriadoResposta(pedido.getToken(), pedido.getStatus(), pedido.getTotal(), pedido.getPagarAte(),
                pedido.getDataEstimadaEntrega(), MENSAGEM);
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

    private String gerarToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
