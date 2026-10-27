package br.com.loja.service;

import br.com.loja.config.PagamentosProperties;
import br.com.loja.dto.EncomendaPublicaResposta;
import br.com.loja.dto.PagamentoIniciadoResposta;
import br.com.loja.dto.PedidoCriadoResposta;
import br.com.loja.dto.PedidoPublicoResposta;
import br.com.loja.dto.ReembolsoRequisicao;
import br.com.loja.model.Cobranca;
import br.com.loja.model.Encomenda;
import br.com.loja.model.MetodoPagamento;
import br.com.loja.model.Orcamento;
import br.com.loja.model.Pedido;
import br.com.loja.model.StatusCobranca;
import br.com.loja.model.StatusEncomenda;
import br.com.loja.model.StatusPedido;
import br.com.loja.pagamento.GatewayPagamento;
import br.com.loja.pagamento.GatewayPagamento.NotificacaoRecebida;
import br.com.loja.pagamento.GatewayPagamento.NovaCobranca;
import br.com.loja.pagamento.GatewayPagamento.PagamentoConsultado;
import br.com.loja.pagamento.PagamentoIndisponivelException;
import br.com.loja.repository.CobrancaRepository;
import br.com.loja.repository.EncomendaRepository;
import br.com.loja.repository.PedidoRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.LimiteExcedidoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pagamento online de pedidos e do sinal das encomendas, pelo checkout hospedado do gateway.
 *
 * <p>Regras:
 * <ul>
 *   <li>a loja nunca vê dados de cartão: só abre a página do gateway e guarda IDs, status e valor;</li>
 *   <li>nenhum aviso é confiável sozinho: o webhook (com assinatura conferida) e a volta do cliente só
 *       dizem QUAL pagamento consultar; o status e o valor vêm sempre de {@link GatewayPagamento#consultar};</li>
 *   <li>idempotente: aplicar o mesmo status de novo não muda nada, e os efeitos (pedido PAGO, item na fila)
 *       só acontecem na primeira vez que a cobrança vira APROVADA;</li>
 *   <li>valor aprovado diferente do cobrado (ou do total atual do pedido) não libera nada: vira DIVERGENTE;</li>
 *   <li>recusado ou expirado não mexe no pedido: ele continua aguardando e a reserva expira normalmente.</li>
 * </ul>
 * As chamadas ao gateway ficam FORA das transações, para não segurar linhas travadas durante a rede.
 * Ordem das travas, igual em toda a aplicação: pedido (ou encomenda) e depois a cobrança.
 */
@Service
public class PagamentoService {

    private static final Logger log = LoggerFactory.getLogger(PagamentoService.class);
    /** Sem esse tempo de sobra, não vale abrir (ou reaproveitar) uma página que vai expirar logo. */
    private static final Duration MARGEM = Duration.ofMinutes(2);
    private static final String CAMINHO_WEBHOOK = "/api/pagamentos/webhook";

    private final SecureRandom aleatorio = new SecureRandom();

    private final GatewayPagamento gateway;
    private final CobrancaRepository cobrancas;
    private final PedidoRepository pedidos;
    private final EncomendaRepository encomendas;
    private final PedidoService pedidoService;
    private final EncomendaService encomendaService;
    private final CobrancaService cobrancaService;
    private final ConfiguracaoService configuracaoService;
    private final LimitadorPorIp limitadorPorIp;
    private final PagamentosProperties propriedades;
    private final TransactionTemplate transacao;
    private final String nomeLoja;

    public PagamentoService(GatewayPagamento gateway, CobrancaRepository cobrancas, PedidoRepository pedidos,
                            EncomendaRepository encomendas, PedidoService pedidoService, EncomendaService encomendaService,
                            CobrancaService cobrancaService, ConfiguracaoService configuracaoService,
                            LimitadorPorIp limitadorPorIp, PagamentosProperties propriedades,
                            PlatformTransactionManager gerenciador, @Value("${loja.nome}") String nomeLoja) {
        this.gateway = gateway;
        this.cobrancas = cobrancas;
        this.pedidos = pedidos;
        this.encomendas = encomendas;
        this.pedidoService = pedidoService;
        this.encomendaService = encomendaService;
        this.cobrancaService = cobrancaService;
        this.configuracaoService = configuracaoService;
        this.limitadorPorIp = limitadorPorIp;
        this.propriedades = propriedades;
        this.transacao = new TransactionTemplate(gerenciador);
        this.nomeLoja = nomeLoja;
    }

    // ===================== Abrir a página de pagamento =====================

    /**
     * Logo depois de criar o pedido: já abre o pagamento no método escolhido. Se o gateway falhar, o pedido
     * continua criado (e reservado) e o cliente tenta de novo pela página do pedido.
     */
    public PedidoCriadoResposta pagarAposCriar(PedidoCriadoResposta criado, MetodoPagamento metodo) {
        if (!gateway.configurado()) {
            return criado.comPagamento(null, "Vamos enviar os dados para pagamento pelo WhatsApp ou e-mail.");
        }
        try {
            return criado.comPagamento(pagarPedido(criado.token(), metodo).url(), null);
        } catch (RecursoNaoEncontradoException robo) {
            return criado; // campo isca: o pedido "criado" não existe
        } catch (RuntimeException e) {
            log.warn("Pedido criado, mas a página de pagamento não abriu: {}", e.getMessage());
            return criado.comPagamento(null, "Seu pedido foi criado, mas não conseguimos abrir o pagamento agora. "
                    + "Tente de novo pelo botão abaixo em alguns instantes.");
        }
    }

    public PagamentoIniciadoResposta pagarPedido(String token, MetodoPagamento metodo) {
        return concluir(transacao.execute(s -> abrirDoPedido(token, metodo)));
    }

    public PagamentoIniciadoResposta pagarSinal(String token, MetodoPagamento metodo) {
        return concluir(transacao.execute(s -> abrirDoSinal(token, metodo)));
    }

    private Abertura abrirDoPedido(String token, MetodoPagamento metodo) {
        Pedido pedido = pedidos.buscarPorTokenComTrava(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não encontrado."));
        if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO) {
            throw new ConflitoException(pedido.getStatus() == StatusPedido.CANCELADO
                    ? "Este pedido foi cancelado. Faça um novo pedido ou fale conosco pelo WhatsApp."
                    : "O pagamento deste pedido já foi confirmado.");
        }
        if (pedido.getPagarAte() == null || pedido.getPagarAte().isBefore(Instant.now().plus(MARGEM))) {
            throw new ConflitoException("O prazo para pagar este pedido terminou. Fale conosco pelo WhatsApp.");
        }
        return abrir(cobrancas.findByPedidoIdOrderByIdAsc(pedido.getId()), metodo, pedido.getTotal(),
                pedido.getPagarAte(), referencia -> Cobranca.doPedido(pedido, referencia, metodo, pedido.getTotal(),
                        pedido.getPagarAte()),
                "Pedido #" + pedido.getId() + " – " + nomeLoja, pedido.getClienteEmail(),
                "/pedido.html?token=" + url(pedido.getToken()));
    }

    private Abertura abrirDoSinal(String token, MetodoPagamento metodo) {
        Encomenda encomenda = encomendas.buscarPorTokenComTrava(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
        Orcamento orcamento = encomenda.getOrcamento().orElse(null);
        if (encomenda.getStatus() != StatusEncomenda.AGUARDANDO_SINAL || orcamento == null) {
            throw new ConflitoException("Esta encomenda não tem sinal aguardando pagamento.");
        }
        BigDecimal sinal = orcamento.getValorSinal();
        Instant pagarAte = Instant.now().plus(propriedades.validadeSinal());
        return abrir(cobrancas.findByEncomendaIdOrderByIdAsc(encomenda.getId()), metodo, sinal, pagarAte,
                referencia -> Cobranca.doSinal(encomenda, referencia, metodo, sinal, pagarAte),
                "Sinal da encomenda #" + encomenda.getId() + " – " + nomeLoja, encomenda.getClienteEmail(),
                "/acompanhar.html?token=" + url(encomenda.getToken()));
    }

    /**
     * Reaproveita a página em aberto do mesmo método e valor (o cliente clicou de novo ou voltou do
     * gateway); senão cancela as outras em aberto (só uma pode ser paga) e grava uma nova cobrança.
     * Roda com o pedido (ou a encomenda) travado.
     */
    private Abertura abrir(List<Cobranca> existentes, MetodoPagamento metodo, BigDecimal valor, Instant pagarAte,
                           Function<String, Cobranca> nova, String descricao, String email, String caminhoDeVolta) {
        if (existentes.stream().anyMatch(c -> c.getStatus().isConfirmada())) {
            throw new ConflitoException("Já recebemos um pagamento e estamos conferindo. Atualize a página em instantes.");
        }
        if (existentes.stream().anyMatch(c -> c.getStatus() == StatusCobranca.EM_ANALISE)) {
            throw new ConflitoException("Seu pagamento está em análise no Mercado Pago. Aguarde a resposta antes de tentar de novo.");
        }
        Instant limite = Instant.now().plus(MARGEM);
        Optional<Cobranca> aberta = existentes.stream()
                .filter(c -> c.getMetodo() == metodo && c.getStatus().isEmAberto() && c.getUrlPagamento() != null
                        && c.getValor().compareTo(valor) == 0 && c.getPagarAte().isAfter(limite))
                .max(Comparator.comparing(Cobranca::getId));
        if (aberta.isPresent()) {
            Cobranca c = aberta.get();
            return new Abertura(c.getId(), c.getUrlPagamento(), null, c.getMetodo(), c.getValor(), c.getPagarAte());
        }
        if (existentes.size() >= propriedades.maximoCobrancas()) {
            throw new LimiteExcedidoException("Muitas tentativas de pagamento. Fale conosco pelo WhatsApp.");
        }
        if (!gateway.configurado()) {
            throw new PagamentoIndisponivelException("Gateway não configurado.", null);
        }
        cobrancaService.cancelarAbertas(existentes, "Substituída por uma nova tentativa de pagamento.");
        Cobranca cobranca = cobrancas.save(nova.apply(gerarReferencia()));
        String notificacao = propriedades.urlPublicaSegura() ? propriedades.base() + CAMINHO_WEBHOOK : null;
        NovaCobranca pedidoAoGateway = new NovaCobranca(cobranca.getReferencia(), metodo, valor, descricao, email, pagarAte,
                configuracaoService.atual().getParcelasMaximas(), propriedades.base() + caminhoDeVolta, notificacao);
        return new Abertura(cobranca.getId(), null, pedidoAoGateway, metodo, valor, pagarAte);
    }

    /** Fora da transação: chama o gateway e grava a página criada (ou desfaz a cobrança se ele falhou). */
    private PagamentoIniciadoResposta concluir(Abertura abertura) {
        if (abertura.urlExistente() != null) {
            return new PagamentoIniciadoResposta(abertura.urlExistente(), abertura.metodo(), abertura.valor(),
                    abertura.pagarAte());
        }
        GatewayPagamento.Checkout checkout;
        try {
            checkout = gateway.criarCheckout(abertura.nova());
        } catch (RuntimeException e) {
            // Sem página no gateway, a cobrança não existe: não conta como tentativa.
            transacao.executeWithoutResult(s -> cobrancas.deleteById(abertura.cobrancaId()));
            throw e instanceof PagamentoIndisponivelException ? e : new PagamentoIndisponivelException(e.getMessage(), e);
        }
        transacao.executeWithoutResult(s -> cobrancas.findById(abertura.cobrancaId())
                .ifPresent(c -> c.definirCheckout(checkout.id(), checkout.url())));
        log.info("Cobrança #{} aberta no gateway ({}).", abertura.cobrancaId(), abertura.metodo());
        return new PagamentoIniciadoResposta(checkout.url(), abertura.metodo(), abertura.valor(), abertura.pagarAte());
    }

    // ===================== Avisos do gateway =====================

    /**
     * Webhook: confere a assinatura, consulta o pagamento na API do gateway e aplica.
     *
     * @throws br.com.loja.pagamento.NotificacaoInvalidaException assinatura inválida (nada é consultado)
     * @throws PagamentoIndisponivelException gateway fora do ar (o gateway reenvia o aviso mais tarde)
     */
    public void receberNotificacao(NotificacaoRecebida notificacao) {
        Optional<String> pagamentoId = gateway.lerNotificacao(notificacao);
        if (pagamentoId.isEmpty()) {
            return; // autêntica, mas não é sobre pagamento (ex.: merchant_order)
        }
        gateway.consultar(pagamentoId.get()).ifPresentOrElse(this::aplicar,
                () -> log.info("Notificação do pagamento {}: o gateway não o encontrou.", pagamentoId.get()));
    }

    /**
     * Volta do cliente (ou o botão "Já paguei"): consulta o pagamento informado na URL de volta ou, sem ele,
     * o último pagamento conhecido do pedido. Só aplica se o pagamento for mesmo de uma cobrança deste pedido.
     */
    public PedidoPublicoResposta conferirPedido(String token, String pagamentoId, String ip) {
        exigirLimite(ip);
        Pedido pedido = transacao.execute(s -> pedidos.findByToken(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não encontrado.")));
        conferir(transacao.execute(s -> cobrancas.findByPedidoIdOrderByIdAsc(pedido.getId())), pagamentoId);
        return pedidoService.buscarPublico(token);
    }

    public EncomendaPublicaResposta conferirSinal(String token, String pagamentoId, String ip) {
        exigirLimite(ip);
        Encomenda encomenda = transacao.execute(s -> encomendas.findByToken(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada.")));
        conferir(transacao.execute(s -> cobrancas.findByEncomendaIdOrderByIdAsc(encomenda.getId())), pagamentoId);
        return encomendaService.buscarPublica(token);
    }

    private void exigirLimite(String ip) {
        String chave = "pagamento:" + ip;
        if (!limitadorPorIp.permitido(chave, propriedades.limiteConferenciasPorIpHora())) {
            throw new LimiteExcedidoException("Muitas consultas seguidas. Aguarde um pouco e atualize a página.");
        }
        limitadorPorIp.registrar(chave);
    }

    private void conferir(List<Cobranca> doAlvo, String pagamentoId) {
        String id = pagamentoId != null ? pagamentoId
                : doAlvo.stream().map(Cobranca::getPagamentoId).filter(p -> p != null).reduce((a, b) -> b).orElse(null);
        if (id == null || !gateway.configurado()) {
            return;
        }
        Set<String> referencias = doAlvo.stream().map(Cobranca::getReferencia).collect(Collectors.toSet());
        try {
            gateway.consultar(id).filter(p -> referencias.contains(p.referencia())).ifPresent(this::aplicar);
        } catch (PagamentoIndisponivelException e) {
            // A página mostra o que já se sabe; o webhook ou uma nova conferência atualiza depois.
            log.info("Conferência do pagamento {} adiada: gateway indisponível.", id);
        }
    }

    /** Aplica o status consultado no gateway, numa transação com o pedido (ou a encomenda) e a cobrança travados. */
    void aplicar(PagamentoConsultado pagamento) {
        transacao.executeWithoutResult(s -> aplicarTravado(pagamento));
    }

    private void aplicarTravado(PagamentoConsultado p) {
        CobrancaRepository.Alvo alvo = cobrancas.alvoPorReferencia(p.referencia()).orElse(null);
        if (alvo == null) {
            log.warn("Pagamento {} com referência desconhecida: ignorado.", p.id());
            return;
        }
        Pedido pedido = alvo.getPedidoId() == null ? null : pedidos.buscarComTrava(alvo.getPedidoId()).orElseThrow();
        Encomenda encomenda = alvo.getEncomendaId() == null ? null : encomendas.buscarComTrava(alvo.getEncomendaId()).orElseThrow();
        Cobranca c = cobrancas.buscarComTrava(alvo.getId()).orElseThrow();

        StatusCobranca anterior = c.getStatus();
        boolean mesmoPagamento = p.id().equals(c.getPagamentoId());
        if (anterior.isConfirmada() && !mesmoPagamento) {
            // Outra tentativa na mesma página depois de confirmada (ex.: aviso atrasado de um cartão recusado).
            if (p.status() == StatusCobranca.APROVADA) {
                log.warn("Cobrança #{} recebeu um segundo pagamento aprovado ({}): confira no painel do gateway.", c.getId(), p.id());
            }
            return;
        }

        BigDecimal esperado = pedido != null ? pedido.getTotal()
                : encomenda.getOrcamento().map(Orcamento::getValorSinal).orElse(null);
        boolean valorConfere = "BRL".equals(p.moeda()) && p.valor().compareTo(c.getValor()) == 0
                && esperado != null && esperado.compareTo(c.getValor()) == 0;
        StatusCobranca novo = p.status() == StatusCobranca.APROVADA && !valorConfere ? StatusCobranca.DIVERGENTE : p.status();

        if (mesmoPagamento && novo == anterior) {
            return; // aviso repetido: nada muda
        }
        if (anterior.isConfirmada() && novo != StatusCobranca.REEMBOLSADA && novo != StatusCobranca.CONTESTADA) {
            return; // confirmada só anda para reembolso ou disputa (consultas fora de ordem não voltam o status)
        }

        c.registrarPagamento(p.id(), novo, p.statusDetalhe());
        log.info("Cobrança #{} ({} #{}): {} → {}.", c.getId(), pedido != null ? "pedido" : "encomenda",
                pedido != null ? pedido.getId() : encomenda.getId(), anterior, novo);
        switch (novo) {
            case APROVADA -> liberar(c, pedido, encomenda);
            case DIVERGENTE -> log.warn("Cobrança #{}: valor aprovado diferente do cobrado; nada foi liberado.", c.getId());
            case REEMBOLSADA, CONTESTADA -> log.warn("Cobrança #{} ficou {} no gateway.", c.getId(), novo);
            default -> {
                // recusado, expirado ou pendente: o pedido continua aguardando
            }
        }
    }

    private void liberar(Cobranca c, Pedido pedido, Encomenda encomenda) {
        String meio = "por " + c.getMetodo().getNome() + " aprovado no Mercado Pago.";
        if (pedido != null) {
            if (pedido.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO) {
                pedidoService.confirmarPagamento(pedido, "Pagamento " + meio);
            } else {
                log.warn("Pagamento aprovado para o pedido #{} em {}: o admin foi alertado.", pedido.getId(), pedido.getStatus());
            }
        } else if (encomenda.getStatus() == StatusEncomenda.AGUARDANDO_SINAL) {
            encomendaService.confirmarSinal(encomenda, "Sinal " + meio);
        } else {
            log.warn("Sinal aprovado para a encomenda #{} em {}: o admin foi alertado.", encomenda.getId(), encomenda.getStatus());
        }
    }

    // ===================== Reembolso (registro manual) =====================

    /** O reembolso é feito no painel do gateway; aqui o admin só registra valor e motivo. Não muda o pedido. */
    public void registrarReembolso(Long cobrancaId, ReembolsoRequisicao r, String autor) {
        transacao.executeWithoutResult(s -> {
            Cobranca c = cobrancas.buscarComTrava(cobrancaId)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Cobrança " + cobrancaId + " não encontrada."));
            if (c.isReembolsoRegistrado()) {
                throw new RegraDeNegocioException("O reembolso desta cobrança já foi registrado.");
            }
            if (!CobrancaMapeador.podeRegistrarReembolso(c)) {
                throw new RegraDeNegocioException("Só dá para registrar reembolso de uma cobrança paga.");
            }
            if (r.valor().compareTo(c.getValor()) > 0) {
                throw new CampoInvalidoException("valor", "O reembolso não pode passar do valor pago ("
                        + NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(c.getValor()) + ").");
            }
            c.registrarReembolso(r.valor(), r.observacao().trim(), autor);
            log.info("Reembolso registrado na cobrança #{}.", c.getId());
        });
    }

    // ===================== Apoio =====================

    /** 24 bytes aleatórios em Base64 de URL (32 caracteres): não revela o ID do pedido ao gateway. */
    private String gerarReferencia() {
        byte[] bytes = new byte[24];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String url(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    /**
     * @param urlExistente página em aberto reaproveitada (nada a criar no gateway)
     * @param nova         o que pedir ao gateway, quando é uma cobrança nova
     */
    private record Abertura(Long cobrancaId, String urlExistente, NovaCobranca nova, MetodoPagamento metodo,
                            BigDecimal valor, Instant pagarAte) {
    }
}
