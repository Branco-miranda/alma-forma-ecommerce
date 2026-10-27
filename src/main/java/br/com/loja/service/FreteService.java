package br.com.loja.service;

import br.com.loja.dto.CarrinhoRequisicao;
import br.com.loja.dto.CotacaoFreteResposta;
import br.com.loja.frete.CacheDeCotacoes;
import br.com.loja.frete.CotacaoTransportadora;
import br.com.loja.frete.CotacaoTransportadora.ServicoCotado;
import br.com.loja.frete.FreteIndisponivelException;
import br.com.loja.frete.Pacote;
import br.com.loja.model.Configuracao;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.FreteReserva;
import br.com.loja.model.OrigemFrete;
import br.com.loja.model.Produto;
import br.com.loja.model.RegiaoFrete;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.repository.FreteReservaRepository;
import br.com.loja.repository.VarianteRepository;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Cotação de frete do checkout. Peso, medidas e preço saem SEMPRE do banco; o navegador manda só
 * CEP, SKU e quantidade. Ordem de tentativa:
 * <ol>
 *   <li>cache curto (mesmo CEP e mesmo pacote);</li>
 *   <li>Melhor Envio, com tempo limite curto;</li>
 *   <li>tabela de reserva por região, se o Melhor Envio falhar ou não atender o CEP. Assim o
 *       checkout nunca fica travado.</li>
 * </ol>
 * Depois, se o frete grátis estiver ligado e o valor dos produtos alcançar o mínimo, a opção mais
 * barata sai por R$ 0,00.
 */
@Service
public class FreteService {

    private static final Logger log = LoggerFactory.getLogger(FreteService.class);
    public static final String CODIGO_RESERVA = "reserva";
    private static final String PREFIXO_MELHOR_ENVIO = "me-";
    private static final String AVISO_RESERVA = "Não conseguimos consultar as transportadoras agora. Mostramos o "
            + "frete padrão para a sua região: o valor abaixo vale para o seu pedido.";

    private final CotacaoTransportadora transportadora;
    private final CacheDeCotacoes cache;
    private final VarianteRepository varianteRepository;
    private final FreteReservaRepository reservaRepository;
    private final ConfiguracaoService configuracaoService;
    private final TransactionTemplate leitura;

    public FreteService(CotacaoTransportadora transportadora, CacheDeCotacoes cache,
                        VarianteRepository varianteRepository, FreteReservaRepository reservaRepository,
                        ConfiguracaoService configuracaoService, PlatformTransactionManager gerenciador) {
        this.transportadora = transportadora;
        this.cache = cache;
        this.varianteRepository = varianteRepository;
        this.reservaRepository = reservaRepository;
        this.configuracaoService = configuracaoService;
        this.leitura = new TransactionTemplate(gerenciador);
        this.leitura.setReadOnly(true);
    }

    /** O frete que vai para o pedido. */
    public record FreteEscolhido(String codigo, String servico, OrigemFrete origem, BigDecimal valor, boolean gratis,
                                 int prazoDias, Pacote pacote) {
    }

    /** Uma opção já com frete grátis aplicado (ainda sem prazo total). */
    private record OpcaoCalculada(String codigo, String servico, String transportadora, BigDecimal preco,
                                  boolean gratis, int prazoDias) {
    }

    private record Calculo(OrigemFrete origem, Pacote pacote, BigDecimal subtotal, int prazoProducaoDias,
                           Configuracao config, List<OpcaoCalculada> opcoes) {
    }

    /** Dados do carrinho lidos do banco, numa transação curta (a chamada HTTP fica fora dela). */
    private record Carrinho(BigDecimal subtotal, int prazoProducaoDias, List<Pacote.Volume> volumes) {
    }

    /** POST /api/frete/cotar. */
    public CotacaoFreteResposta cotar(String cep, List<CarrinhoRequisicao.Item> itens) {
        Calculo c = calcular(digitos(cep), itens);
        LocalDate hoje = EncomendaService.hoje();
        List<CotacaoFreteResposta.Opcao> opcoes = c.opcoes().stream()
                .map(o -> {
                    int prazoTotal = c.prazoProducaoDias() + o.prazoDias();
                    return new CotacaoFreteResposta.Opcao(o.codigo(), o.servico(), o.transportadora(), o.preco(),
                            o.gratis(), o.prazoDias(), prazoTotal, DiasUteis.somar(hoje, prazoTotal),
                            c.subtotal().add(o.preco()));
                })
                .toList();
        return new CotacaoFreteResposta(c.origem(), c.origem() == OrigemFrete.TABELA_RESERVA ? AVISO_RESERVA : null,
                c.subtotal(), c.prazoProducaoDias(), freteGratisAcima(c.config()), opcoes);
    }

    /**
     * Recalcula o frete ao criar o pedido e devolve a opção escolhida. O valor que o navegador viu
     * não importa: vale o que o servidor calcula agora (normalmente sai do cache).
     *
     * @throws ConflitoException se a opção escolhida não existe mais (ex.: o Melhor Envio caiu
     *                           entre a cotação e o pedido): o checkout cota de novo e o cliente escolhe
     */
    public FreteEscolhido escolher(String cep, List<CarrinhoRequisicao.Item> itens, String codigo) {
        Calculo c = calcular(digitos(cep), itens);
        return c.opcoes().stream()
                .filter(o -> o.codigo().equals(codigo))
                .findFirst()
                .map(o -> new FreteEscolhido(o.codigo(), o.servico(), c.origem(), o.preco(), o.gratis(), o.prazoDias(),
                        c.pacote()))
                .orElseThrow(() -> new ConflitoException(
                        "A opção de frete escolhida não está mais disponível. Escolha o frete de novo."));
    }

    /** Pronta entrega: dias de preparo (configuração). Sob encomenda: prazo de produção do produto. */
    static int prazoDeProducao(Disponibilidade disponibilidade, Integer prazoProduto, Configuracao config) {
        if (disponibilidade == Disponibilidade.SOB_ENCOMENDA) {
            return prazoProduto == null ? 0 : prazoProduto;
        }
        return config.getPreparoProntaEntregaDias();
    }

    // ===================== Cálculo =====================

    private Calculo calcular(String cep, List<CarrinhoRequisicao.Item> itens) {
        Configuracao config = configuracaoService.atual();
        Carrinho carrinho = leitura.execute(status -> carregar(itens, config));
        Pacote pacote = Pacote.empilhar(carrinho.volumes(), carrinho.subtotal());

        OrigemFrete origem = OrigemFrete.MELHOR_ENVIO;
        List<OpcaoCalculada> opcoes = consultarMelhorEnvio(cep, pacote);
        if (opcoes.isEmpty()) {
            origem = OrigemFrete.TABELA_RESERVA;
            opcoes = List.of(reserva(cep));
        }
        return new Calculo(origem, pacote, carrinho.subtotal(), carrinho.prazoProducaoDias(), config,
                aplicarFreteGratis(opcoes, carrinho.subtotal(), config));
    }

    /** Cache primeiro; falha ou nenhuma transportadora para o trecho = lista vazia (vai para a reserva). */
    private List<OpcaoCalculada> consultarMelhorEnvio(String cep, Pacote pacote) {
        List<ServicoCotado> servicos;
        Optional<List<ServicoCotado>> guardados = cache.buscar(cep, pacote);
        if (guardados.isPresent()) {
            servicos = guardados.get();
        } else {
            try {
                servicos = transportadora.cotar(cep, pacote);
            } catch (FreteIndisponivelException e) {
                return List.of();
            }
            if (servicos.isEmpty()) {
                log.warn("Nenhuma transportadora atendeu o CEP {} com o pacote {}; usando a tabela de reserva.",
                        cep.substring(0, 5) + "-***", pacote);
                return List.of();
            }
            cache.guardar(cep, pacote, servicos);
        }
        return servicos.stream()
                .sorted(Comparator.comparing(ServicoCotado::preco).thenComparingInt(ServicoCotado::prazoDias))
                .map(s -> new OpcaoCalculada(PREFIXO_MELHOR_ENVIO + s.id(), nomeDoServico(s), s.transportadora(),
                        s.preco(), false, s.prazoDias()))
                .toList();
    }

    private OpcaoCalculada reserva(String cep) {
        RegiaoFrete regiao = RegiaoFrete.doCep(cep);
        FreteReserva linha = reservaRepository.findById(regiao)
                .orElseThrow(() -> new IllegalStateException("Tabela de frete de reserva sem a região " + regiao));
        return new OpcaoCalculada(CODIGO_RESERVA, "Entrega padrão", null, linha.getValor(), false, linha.getPrazoDias());
    }

    /** Só a opção mais barata fica grátis; as outras (mais rápidas) continuam com preço. */
    private static List<OpcaoCalculada> aplicarFreteGratis(List<OpcaoCalculada> opcoes, BigDecimal subtotal,
                                                           Configuracao config) {
        if (freteGratisAcima(config) == null || subtotal.compareTo(config.getFreteGratisAcima()) < 0) {
            return opcoes;
        }
        OpcaoCalculada maisBarata = opcoes.stream().min(Comparator.comparing(OpcaoCalculada::preco)).orElseThrow();
        List<OpcaoCalculada> resultado = new ArrayList<>();
        for (OpcaoCalculada o : opcoes) {
            resultado.add(o == maisBarata
                    ? new OpcaoCalculada(o.codigo(), o.servico(), o.transportadora(), BigDecimal.ZERO.setScale(2), true,
                    o.prazoDias())
                    : o);
        }
        return resultado;
    }

    private static BigDecimal freteGratisAcima(Configuracao config) {
        return config.isFreteGratisAtivo() ? config.getFreteGratisAcima() : null;
    }

    /**
     * Lê as variantes publicadas, soma o valor dos produtos e monta os volumes. Produto sem peso ou
     * sem medidas da embalagem é recusado: um frete chutado poderia sair muito abaixo do real.
     */
    private Carrinho carregar(List<CarrinhoRequisicao.Item> itens, Configuracao config) {
        BigDecimal subtotal = BigDecimal.ZERO;
        int producao = 0;
        List<Pacote.Volume> volumes = new ArrayList<>();
        for (Map.Entry<String, Integer> item : agruparPorSku(itens).entrySet()) {
            Variante variante = varianteRepository.findBySku(item.getKey())
                    .filter(v -> v.getProduto().getStatus() == StatusProduto.PUBLICADO)
                    .orElseThrow(() -> new ConflitoException(
                            "Um dos produtos do carrinho não está mais disponível. Atualize o carrinho."));
            Produto produto = variante.getProduto();
            if (!produto.temDadosDeFrete()) {
                log.warn("Frete recusado: o produto #{} está sem peso ou medidas da embalagem.", produto.getId());
                throw new RegraDeNegocioException("Não conseguimos calcular o frete de \"" + produto.getNome()
                        + "\": faltam o peso ou as medidas da embalagem. Fale conosco pelo WhatsApp para finalizar.");
            }
            int quantidade = item.getValue();
            subtotal = subtotal.add(produto.getPrecoVenda().multiply(BigDecimal.valueOf(quantidade)));
            producao = Math.max(producao, prazoDeProducao(produto.getDisponibilidade(), produto.getPrazoProducaoDias(), config));
            volumes.add(new Pacote.Volume(produto.getPesoEmbaladoGramas(), produto.getEmbalagemComprimentoCm(),
                    produto.getEmbalagemLarguraCm(), produto.getEmbalagemAlturaCm(), quantidade));
        }
        return new Carrinho(subtotal, producao, volumes);
    }

    /** O mesmo SKU repetido vira um item só (até 99 unidades), como no carrinho e no pedido. */
    static Map<String, Integer> agruparPorSku(List<CarrinhoRequisicao.Item> itens) {
        Map<String, Integer> agrupados = new LinkedHashMap<>();
        for (CarrinhoRequisicao.Item item : itens) {
            agrupados.merge(item.sku().trim(), item.quantidade(), (a, b) -> Math.min(a + b, 99));
        }
        return agrupados;
    }

    /** "Correios PAC": a transportadora na frente, se o nome do serviço ainda não a inclui. */
    private static String nomeDoServico(ServicoCotado s) {
        if (s.transportadora() == null || s.transportadora().isBlank()
                || s.nome().toLowerCase(Locale.ROOT).contains(s.transportadora().toLowerCase(Locale.ROOT))) {
            return s.nome();
        }
        return s.transportadora() + " " + s.nome();
    }

    private static String digitos(String cep) {
        return cep.replaceAll("\\D", "");
    }
}
