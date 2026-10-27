package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.config.EncomendasProperties;
import br.com.loja.dto.EncomendaAdminResposta;
import br.com.loja.dto.EncomendaCriadaResposta;
import br.com.loja.dto.EncomendaPublicaResposta;
import br.com.loja.dto.EncomendaRequisicao;
import br.com.loja.dto.EncomendaResumoResposta;
import br.com.loja.dto.EstimativaRequisicao;
import br.com.loja.dto.OrcamentoRequisicao;
import br.com.loja.dto.PaginaResposta;
import br.com.loja.model.Encomenda;
import br.com.loja.model.EstimativaCusto;
import br.com.loja.model.Filamento;
import br.com.loja.model.HistoricoEncomenda;
import br.com.loja.model.ImagemEncomenda;
import br.com.loja.model.Orcamento;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusEncomenda;
import br.com.loja.model.StatusProduto;
import br.com.loja.notificacao.Notificador;
import br.com.loja.notificacao.Notificador.EncomendaNotificada;
import br.com.loja.repository.EncomendaRepository;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.LimiteExcedidoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import br.com.loja.service.excecao.TransicaoInvalidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Encomendas personalizadas: criação pelo cliente, orçamento pelo admin, aprovação pelo cliente e
 * acompanhamento até a entrega. Toda mudança de status passa por {@link #transicionar}, que valida
 * a transição, grava o histórico e aplica os efeitos (fila de produção, avisos).
 */
@Service
public class EncomendaService {

    private static final Logger log = LoggerFactory.getLogger(EncomendaService.class);

    /** Datas de validade são do calendário da loja, não do servidor (que pode estar em UTC). */
    static final ZoneId FUSO_DA_LOJA = ZoneId.of("America/Sao_Paulo");
    private static final int TAMANHO_PAGINA_MAXIMO = 100;
    private static final String MENSAGEM_RECEBIDA =
            "Recebemos sua encomenda! Guarde este link para acompanhar o orçamento e o andamento.";

    private final SecureRandom aleatorio = new SecureRandom();

    private final EncomendaRepository repository;
    private final ProdutoRepository produtoRepository;
    private final FilamentoService filamentoService;
    private final FilaProducaoService filaService;
    private final ConfiguracaoService configuracaoService;
    private final ArmazenamentoImagens armazenamento;
    private final ValidadorDeImagem validadorDeImagem;
    private final LimitadorPorIp limitadorPorIp;
    private final EncomendasProperties propriedades;
    private final EncomendaMapeador mapeador;
    private final Notificador notificador;
    private final CobrancaService cobrancaService;

    public EncomendaService(EncomendaRepository repository, ProdutoRepository produtoRepository,
                            FilamentoService filamentoService, FilaProducaoService filaService,
                            ConfiguracaoService configuracaoService, ArmazenamentoImagens armazenamento,
                            ValidadorDeImagem validadorDeImagem, LimitadorPorIp limitadorPorIp,
                            EncomendasProperties propriedades, EncomendaMapeador mapeador, Notificador notificador,
                            CobrancaService cobrancaService) {
        this.repository = repository;
        this.produtoRepository = produtoRepository;
        this.filamentoService = filamentoService;
        this.filaService = filaService;
        this.configuracaoService = configuracaoService;
        this.armazenamento = armazenamento;
        this.validadorDeImagem = validadorDeImagem;
        this.limitadorPorIp = limitadorPorIp;
        this.propriedades = propriedades;
        this.mapeador = mapeador;
        this.notificador = notificador;
        this.cobrancaService = cobrancaService;
    }

    // ===================== Público =====================

    @Transactional
    public EncomendaCriadaResposta criar(EncomendaRequisicao r, List<MultipartFile> imagens, String ip) {
        // Robô: responde como se tivesse dado certo (para ele não aprender a contornar), mas não grava nada.
        if (r.website() != null && !r.website().isBlank()) {
            log.info("Encomenda descartada: campo isca preenchido (provável robô).");
            return new EncomendaCriadaResposta(gerarToken(), StatusEncomenda.SOLICITADA, MENSAGEM_RECEBIDA);
        }

        // Campos de arquivo deixados vazios no formulário chegam como arquivos vazios: são ignorados.
        List<MultipartFile> arquivos = imagens == null ? List.of()
                : imagens.stream().filter(arquivo -> arquivo != null && !arquivo.isEmpty()).toList();
        if (arquivos.size() > propriedades.maxImagens()) {
            throw new RegraDeNegocioException("Envie no máximo " + propriedades.maxImagens() + " imagens de referência.");
        }

        if (!limitadorPorIp.permitido("encomenda:" + ip, propriedades.limitePorIpHora())) {
            throw new LimiteExcedidoException("Muitas encomendas enviadas a partir desta conexão. Tente de novo mais tarde.");
        }
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        Instant ontem = Instant.now().minus(Duration.ofDays(1));
        if (repository.countByClienteEmailAndCriadoEmAfter(email, ontem) >= propriedades.limitePorEmailDia()) {
            throw new LimiteExcedidoException("Este e-mail já enviou muitas encomendas nas últimas 24 horas. "
                    + "Tente de novo amanhã ou fale conosco pelo WhatsApp.");
        }

        Produto produtoBase = null;
        // Só produtos publicados: rascunhos não podem ter a existência revelada.
        if (r.produtoBaseId() != null) {
            produtoBase = produtoRepository.findById(r.produtoBaseId())
                    .filter(p -> p.getStatus() == StatusProduto.PUBLICADO)
                    .orElseThrow(() -> new CampoInvalidoException("produtoBaseId", "Produto não encontrado no catálogo."));
        } else if (ProdutoService.limpar(r.produtoBaseSlug()) != null) {
            produtoBase = produtoRepository.findBySlugAndStatus(r.produtoBaseSlug().trim(), StatusProduto.PUBLICADO)
                    .orElseThrow(() -> new CampoInvalidoException("produtoBaseSlug", "Produto não encontrado no catálogo."));
        }

        // Valida todas as imagens antes de gravar qualquer coisa.
        List<ValidadorDeImagem.ImagemValidada> validadas = arquivos.stream()
                .map(arquivo -> validadorDeImagem.validar(arquivo, "imagens"))
                .toList();

        Encomenda encomenda = repository.save(new Encomenda(gerarToken(), r.nome().trim(), email, r.whatsapp().trim(),
                produtoBase, r.descricao().trim(), ProdutoService.limpar(r.personalizacao()),
                ProdutoService.limpar(r.corDesejada()), ProdutoService.limpar(r.medidasAproximadas())));

        for (ValidadorDeImagem.ImagemValidada imagem : validadas) {
            // Fora de "produtos/": não é servida publicamente (ver WebConfig).
            String chave = "encomendas/" + encomenda.getId() + "/" + UUID.randomUUID() + "." + imagem.tipo().getExtensao();
            armazenamento.salvar(chave, new ByteArrayInputStream(imagem.conteudo()));
            Transacoes.seForDesfeita(() -> armazenamento.remover(chave));
            encomenda.adicionarImagem(new ImagemEncomenda(encomenda, chave, imagem.tipo().getTipoConteudo(),
                    imagem.conteudo().length));
        }

        EncomendaNotificada notificada = paraNotificacao(encomenda);
        Transacoes.aposCommit(() -> {
            limitadorPorIp.registrar("encomenda:" + ip);
            notificador.encomendaRecebida(notificada);
        });
        return new EncomendaCriadaResposta(encomenda.getToken(), encomenda.getStatus(), MENSAGEM_RECEBIDA);
    }

    @Transactional(readOnly = true)
    public EncomendaPublicaResposta buscarPublica(String token) {
        return mapeador.paraPublico(buscarPorToken(token), hoje());
    }

    @Transactional
    public EncomendaPublicaResposta aprovar(String token) {
        Encomenda encomenda = repository.buscarPorTokenComTrava(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
        if (encomenda.getStatus() != StatusEncomenda.ORCADA) {
            throw new TransicaoInvalidaException("Não há orçamento aguardando sua resposta.");
        }
        exigirOrcamentoValido(encomenda);
        transicionar(encomenda, StatusEncomenda.APROVADA_PELO_CLIENTE, HistoricoEncomenda.AUTOR_CLIENTE, null);
        return mapeador.paraPublico(encomenda, hoje());
    }

    @Transactional
    public EncomendaPublicaResposta recusar(String token) {
        Encomenda encomenda = buscarPorToken(token);
        if (encomenda.getStatus() != StatusEncomenda.ORCADA) {
            throw new TransicaoInvalidaException("Não há orçamento aguardando sua resposta.");
        }
        transicionar(encomenda, StatusEncomenda.RECUSADA, HistoricoEncomenda.AUTOR_CLIENTE, "Orçamento recusado pelo cliente.");
        return mapeador.paraPublico(encomenda, hoje());
    }

    // ===================== Admin =====================

    /** @param status vazio lista todas; um ou mais status filtram (ex.: as que aguardam o cliente) */
    @Transactional(readOnly = true)
    public PaginaResposta<EncomendaResumoResposta> listar(List<StatusEncomenda> status, int pagina, int tamanho) {
        Pageable pageable = PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanho, 1, TAMANHO_PAGINA_MAXIMO),
                Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.desc("id")));
        boolean semFiltro = status == null || status.isEmpty();
        return PaginaResposta.de((semFiltro ? repository.findAll(pageable) : repository.findByStatusIn(status, pageable))
                .map(mapeador::paraResumo));
    }

    @Transactional(readOnly = true)
    public EncomendaAdminResposta buscarAdmin(Long id) {
        return mapeador.paraAdmin(buscarEntidade(id), hoje());
    }

    /** Grava a estimativa interna e devolve a encomenda com custo e preço sugerido calculados. Não muda o status. */
    @Transactional
    public EncomendaAdminResposta salvarEstimativa(Long id, EstimativaRequisicao r) {
        Encomenda encomenda = buscarEntidade(id);
        if (encomenda.getStatus().isFinal()) {
            throw new TransicaoInvalidaException("A encomenda já está encerrada (" + encomenda.getStatus() + ").");
        }
        Map<Filamento, BigDecimal> gramas = new LinkedHashMap<>();
        Set<Long> vistos = new HashSet<>();
        for (EstimativaRequisicao.Filamento item : r.filamentos() == null ? List.<EstimativaRequisicao.Filamento>of() : r.filamentos()) {
            if (!vistos.add(item.filamentoId())) {
                throw new RegraDeNegocioException("O filamento " + item.filamentoId() + " foi informado mais de uma vez.");
            }
            gramas.put(filamentoService.buscarEntidade(item.filamentoId()), item.gramas());
        }
        encomenda.definirEstimativa(new EstimativaCusto(r.tempoImpressaoMin(), r.tempoMontagemMin(),
                r.custoEmbalagem(), r.custoComponentes()), gramas);
        repository.flush();
        return mapeador.paraAdmin(encomenda, hoje());
    }

    /** Envia (ou refaz) o orçamento: a encomenda vai para ORCADA e o cliente é avisado. */
    @Transactional
    public EncomendaAdminResposta orcar(Long id, OrcamentoRequisicao r, String autor) {
        Encomenda encomenda = buscarEntidade(id);
        if (!encomenda.getStatus().podeIrPara(StatusEncomenda.ORCADA)) {
            throw new TransicaoInvalidaException("Não é possível orçar uma encomenda em " + encomenda.getStatus() + ".");
        }
        BigDecimal sinal = r.percentualSinal() != null ? r.percentualSinal()
                : configuracaoService.atual().getPercentualSinalPadrao();
        Orcamento orcamento = new Orcamento(r.valorTotal(), sinal, r.prazoDias(), hoje().plusDays(r.validadeDias()),
                ProdutoService.limpar(r.observacaoCliente()));
        encomenda.definirOrcamento(orcamento);
        transicionar(encomenda, StatusEncomenda.ORCADA, autor, "Orçamento de " + reais(r.valorTotal()) + ".");
        repository.flush();
        return mapeador.paraAdmin(encomenda, hoje());
    }

    @Transactional
    public EncomendaAdminResposta mudarStatus(Long id, StatusEncomenda novo, String observacao, String autor) {
        // Travada: o sinal pode ser confirmado pelo gateway ao mesmo tempo.
        Encomenda encomenda = repository.buscarComTrava(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda " + id + " não encontrada."));
        if (novo == StatusEncomenda.ORCADA) {
            throw new TransicaoInvalidaException("Para orçar, use PUT /api/admin/encomendas/{id}/orcamento.");
        }
        if (novo == StatusEncomenda.APROVADA_PELO_CLIENTE) {
            // Ex.: o cliente aprovou pelo WhatsApp e o admin registra. Valem as mesmas regras do link.
            exigirOrcamentoValido(encomenda);
        }
        transicionar(encomenda, novo, autor, ProdutoService.limpar(observacao));
        repository.flush();
        return mapeador.paraAdmin(encomenda, hoje());
    }

    @Transactional
    public EncomendaAdminResposta adicionarNota(Long id, String texto, String autor) {
        Encomenda encomenda = buscarEntidade(id);
        encomenda.adicionarNota(texto.trim(), autor);
        repository.flush();
        return mapeador.paraAdmin(encomenda, hoje());
    }

    @Transactional(readOnly = true)
    public ArquivoImagem lerImagem(Long id, Long imagemId) {
        ImagemEncomenda imagem = buscarEntidade(id).getImagens().stream()
                .filter(img -> img.getId().equals(imagemId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Imagem " + imagemId + " não encontrada nesta encomenda."));
        return new ArquivoImagem(armazenamento.ler(imagem.getChave()), imagem.getTipoConteudo());
    }

    public record ArquivoImagem(byte[] conteudo, String tipoConteudo) {
    }

    /** Sinal aprovado no gateway (já conferido pelo PagamentoService, com a encomenda travada). */
    void confirmarSinal(Encomenda encomenda, String observacao) {
        transicionar(encomenda, StatusEncomenda.SINAL_PAGO, HistoricoEncomenda.AUTOR_SISTEMA, observacao);
    }

    // ===================== Transições =====================

    /**
     * Valida e aplica a mudança de status, com os efeitos:
     * <ul>
     *   <li>APROVADA_PELO_CLIENTE: passa sozinha para AGUARDANDO_SINAL (o cliente já pode pagar o sinal pelo link);</li>
     *   <li>SINAL_PAGO: cria o item na fila de produção (origem ENCOMENDA), passa sozinho para NA_FILA e
     *       cancela as outras páginas de pagamento do sinal em aberto;</li>
     *   <li>PRONTA ou CANCELADA: tira a encomenda da fila (se estiver lá); CANCELADA também cancela as páginas
     *       de pagamento em aberto;</li>
     *   <li>todas: avisam o cliente depois do commit.</li>
     * </ul>
     */
    private void transicionar(Encomenda encomenda, StatusEncomenda novo, String autor, String observacao) {
        StatusEncomenda atual = encomenda.getStatus();
        if (!encomenda.mudarStatus(novo, autor, observacao)) {
            throw new TransicaoInvalidaException("Não é possível passar de " + atual + " para " + novo + ".");
        }

        switch (novo) {
            case APROVADA_PELO_CLIENTE -> encomenda.mudarStatus(StatusEncomenda.AGUARDANDO_SINAL,
                    HistoricoEncomenda.AUTOR_SISTEMA, "Aguardando o pagamento do sinal.");
            case SINAL_PAGO -> {
                filaService.adicionarEncomenda(encomenda);
                encomenda.mudarStatus(StatusEncomenda.NA_FILA, HistoricoEncomenda.AUTOR_SISTEMA,
                        "Entrou na fila de produção.");
                cobrancaService.cancelarAbertasDaEncomenda(encomenda.getId(), "O sinal já foi pago.");
            }
            case PRONTA -> filaService.removerEncomenda(encomenda.getId());
            case CANCELADA -> {
                filaService.removerEncomenda(encomenda.getId());
                cobrancaService.cancelarAbertasDaEncomenda(encomenda.getId(), "Encomenda cancelada.");
            }
            default -> {
                // sem efeito extra
            }
        }

        EncomendaNotificada notificada = paraNotificacao(encomenda);
        StatusEncomenda statusFinal = encomenda.getStatus();
        Transacoes.aposCommit(() -> {
            if (statusFinal == StatusEncomenda.ORCADA) {
                notificador.orcamentoEnviado(notificada);
            } else {
                notificador.statusAlterado(notificada, statusFinal);
            }
        });
    }

    private void exigirOrcamentoValido(Encomenda encomenda) {
        Orcamento orcamento = encomenda.getOrcamento()
                .orElseThrow(() -> new TransicaoInvalidaException("A encomenda ainda não tem orçamento."));
        if (orcamento.isVencidoEm(hoje())) {
            throw new TransicaoInvalidaException("O orçamento venceu em "
                    + orcamento.getValidoAte().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ". Peça um novo orçamento.");
        }
    }

    // ===================== Apoio =====================

    private Encomenda buscarPorToken(String token) {
        return repository.findByToken(token)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
    }

    private Encomenda buscarEntidade(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda " + id + " não encontrada."));
    }

    /** 32 bytes aleatórios (256 bits) em Base64 de URL: 43 caracteres, impossível de adivinhar. */
    private String gerarToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static EncomendaNotificada paraNotificacao(Encomenda e) {
        return new EncomendaNotificada(e.getId(), e.getToken(), e.getClienteNome(), e.getClienteEmail());
    }

    static LocalDate hoje() {
        return LocalDate.now(FUSO_DA_LOJA);
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
    }
}
