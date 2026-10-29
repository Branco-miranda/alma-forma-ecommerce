package br.com.loja.controller;

import br.com.loja.dto.ChatConversaResposta;
import br.com.loja.dto.ChatMensagemResposta;
import br.com.loja.dto.ChatRequisicao;
import br.com.loja.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chat de atendimento da vitrine (sem login; o POST exige o token CSRF, como todo POST). O navegador
 * nunca fala com o agente: quem fala é a loja, com a chave que só o servidor conhece.
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    /**
     * Guarda a pergunta e a repassa ao agente. 202 com o código para consultar (e, se a FAQ respondeu, já
     * com a resposta); 429 acima do limite; 503 se o agente não aceitou. O IP vem de getRemoteAddr()
     * (ver o README sobre proxy reverso).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ChatMensagemResposta perguntar(@Valid @RequestBody ChatRequisicao requisicao, HttpServletRequest request) {
        return service.perguntar(requisicao, request.getRemoteAddr());
    }

    /** Situação da pergunta: o navegador consulta a cada ~2 s até chegar a resposta. */
    @GetMapping("/{id}")
    public ChatMensagemResposta consultar(@PathVariable String id) {
        return service.consultar(id);
    }

    /** Últimas mensagens da conversa (o token fica no navegador do cliente). */
    @GetMapping("/conversas/{token}")
    public ChatConversaResposta conversa(@PathVariable String token) {
        return service.buscarConversa(token);
    }
}
