package br.com.loja.controller;

import br.com.loja.cep.CepIndisponivelException;
import br.com.loja.dto.ErroChatResposta;
import br.com.loja.dto.ErroFilamentoInsuficienteResposta;
import br.com.loja.dto.ErroResposta;
import br.com.loja.dto.ErroValidacaoResposta;
import br.com.loja.pagamento.NotificacaoInvalidaException;
import br.com.loja.pagamento.PagamentoIndisponivelException;
import br.com.loja.service.excecao.AtendimentoIndisponivelException;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.FilamentoInsuficienteException;
import br.com.loja.service.excecao.LimiteExcedidoException;
import br.com.loja.service.excecao.TransicaoInvalidaException;
import br.com.loja.service.excecao.ImagemMuitoGrandeException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import br.com.loja.service.excecao.TipoImagemNaoSuportadoException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converte exceções em respostas JSON com status HTTP adequado, num formato único
 * ({"erro": "..."}) que o front-end pode exibir diretamente.
 */
@RestControllerAdvice
public class TratadorDeErros {

    /** Cobre JSON (@RequestBody) e formulários (@ModelAttribute): MethodArgumentNotValidException é uma BindException. */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroValidacaoResposta validacao(BindException e) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (FieldError erro : e.getBindingResult().getFieldErrors()) {
            campos.putIfAbsent(erro.getField(), erro.getDefaultMessage());
        }
        return new ErroValidacaoResposta("Dados inválidos.", campos);
    }

    /** Regras que envolvem mais de um campo; mesmo formato da validação comum. */
    @ExceptionHandler(CampoInvalidoException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroValidacaoResposta campoInvalido(CampoInvalidoException e) {
        return new ErroValidacaoResposta("Dados inválidos.", Map.of(e.getCampo(), e.getMessage()));
    }

    @ExceptionHandler(TransicaoInvalidaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErroResposta transicaoInvalida(TransicaoInvalidaException e) {
        return new ErroResposta(e.getMessage());
    }

    /** Serviço de CEP fora do ar: a vitrine deixa o cliente preencher cidade e estado à mão. */
    @ExceptionHandler(CepIndisponivelException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErroResposta cepIndisponivel(CepIndisponivelException e) {
        return new ErroResposta("Não foi possível consultar o CEP agora. Preencha cidade e estado à mão.");
    }

    /** Gateway fora do ar: o pedido continua reservado e o cliente tenta pagar de novo. */
    @ExceptionHandler(PagamentoIndisponivelException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErroResposta pagamentoIndisponivel(PagamentoIndisponivelException e) {
        return new ErroResposta("Não conseguimos abrir o pagamento agora. Tente de novo em instantes "
                + "ou fale conosco pelo WhatsApp.");
    }

    /** O agente do chat não aceitou a pergunta: o texto já vem pronto para o cliente. */
    @ExceptionHandler(AtendimentoIndisponivelException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErroChatResposta atendimentoIndisponivel(AtendimentoIndisponivelException e) {
        return new ErroChatResposta(e.getMessage(), e.getMotivo(), e.getConversa(), e.getMensagemId());
    }

    /** Webhook sem assinatura válida. */
    @ExceptionHandler(NotificacaoInvalidaException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErroResposta notificacaoInvalida(NotificacaoInvalidaException e) {
        return new ErroResposta("Assinatura inválida.");
    }

    @ExceptionHandler(LimiteExcedidoException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ErroResposta limiteExcedido(LimiteExcedidoException e) {
        return new ErroResposta(e.getMessage());
    }

    @ExceptionHandler(FilamentoInsuficienteException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErroFilamentoInsuficienteResposta filamentoInsuficiente(FilamentoInsuficienteException e) {
        return new ErroFilamentoInsuficienteResposta(e.getMessage(), e.getFaltas());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroResposta requisicaoMalFormada() {
        return new ErroResposta("Requisição mal formada: confira o JSON e os parâmetros enviados.");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroResposta arquivoAusente() {
        return new ErroResposta("Envie o arquivo de imagem no campo \"arquivo\".");
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroResposta regraDeNegocio(RegraDeNegocioException e) {
        return new ErroResposta(e.getMessage());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErroResposta naoEncontrado(RecursoNaoEncontradoException e) {
        return new ErroResposta(e.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErroResposta conflito(ConflitoException e) {
        return new ErroResposta(e.getMessage());
    }

    /** Rede de segurança para restrições do banco (ex.: dois cadastros simultâneos com o mesmo slug ou SKU). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErroResposta violacaoNoBanco() {
        return new ErroResposta("A operação conflita com dados já existentes (ex.: slug ou SKU repetido).");
    }

    @ExceptionHandler(TipoImagemNaoSuportadoException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public ErroResposta tipoImagem(TipoImagemNaoSuportadoException e) {
        return new ErroResposta(e.getMessage());
    }

    @ExceptionHandler(ImagemMuitoGrandeException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ErroResposta imagemGrande(ImagemMuitoGrandeException e) {
        return new ErroResposta(e.getMessage());
    }

    /** Disparada pelo próprio servidor quando o upload passa de spring.servlet.multipart.max-file-size. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ErroResposta uploadGrande() {
        return new ErroResposta("Arquivo grande demais.");
    }
}
