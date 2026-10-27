package br.com.loja.config;

import br.com.loja.service.PedidoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Rotina que, a cada minuto, cancela os pedidos não pagos no prazo e devolve o estoque reservado.
 * Pode ser desligada com loja.pedidos.expiracao-automatica=false (os testes desligam e chamam a
 * expiração diretamente, para não concorrer com eles).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "loja.pedidos.expiracao-automatica", havingValue = "true", matchIfMissing = true)
public class AgendamentoConfig {

    private static final Logger log = LoggerFactory.getLogger(AgendamentoConfig.class);

    private final PedidoService pedidoService;

    public AgendamentoConfig(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @Scheduled(fixedDelayString = "${loja.pedidos.intervalo-expiracao:PT1M}", initialDelayString = "PT30S")
    public void expirarPedidosVencidos() {
        int cancelados = pedidoService.expirarVencidos();
        if (cancelados > 0) {
            log.info("{} pedido(s) cancelado(s) por falta de pagamento no prazo.", cancelados);
        }
    }
}
