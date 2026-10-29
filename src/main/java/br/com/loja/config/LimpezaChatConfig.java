package br.com.loja.config;

import br.com.loja.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Rotina que apaga as conversas do chat sem pergunta nova há mais que loja.chat.retencao (padrão 90 dias):
 * o texto das conversas pode ter dados pessoais (LGPD). Separada da expiração dos pedidos para uma não
 * depender da outra. Os testes desligam (loja.chat.limpeza-automatica=false) e chamam a limpeza direto.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "loja.chat.limpeza-automatica", havingValue = "true", matchIfMissing = true)
public class LimpezaChatConfig {

    private static final Logger log = LoggerFactory.getLogger(LimpezaChatConfig.class);

    private final ChatService chatService;

    public LimpezaChatConfig(ChatService chatService) {
        this.chatService = chatService;
    }

    @Scheduled(fixedDelayString = "${loja.chat.intervalo-limpeza:PT6H}", initialDelayString = "PT1M")
    public void apagarConversasAntigas() {
        int apagadas = chatService.apagarConversasAntigas();
        if (apagadas > 0) {
            log.info("Chat: {} conversa(s) antiga(s) apagada(s).", apagadas);
        }
    }
}
