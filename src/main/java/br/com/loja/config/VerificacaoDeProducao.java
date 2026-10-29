package br.com.loja.config;

import br.com.loja.chat.AgenteAtendimento;
import br.com.loja.pagamento.GatewayPagamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * No perfil "prod", confere na subida o que não pode faltar e se recusa a subir sem isso (melhor falhar no
 * deploy do que vender com o cookie de sessão trafegando sem HTTPS). O que é só recomendado vira aviso no log.
 */
@Component
@Profile("prod")
public class VerificacaoDeProducao {

    private static final Logger log = LoggerFactory.getLogger(VerificacaoDeProducao.class);

    public VerificacaoDeProducao(PagamentosProperties pagamentos,
                                 @Value("${server.servlet.session.cookie.secure:false}") boolean cookieSeguro,
                                 @Value("${loja.imagens.tipo:local}") String armazenamento,
                                 GatewayPagamento gateway, AgenteAtendimento agente) {
        List<String> erros = new ArrayList<>();
        if (!pagamentos.urlPublicaSegura()) {
            erros.add("LOJA_URL_PUBLICA precisa ser o endereço HTTPS da loja (ex.: https://almaforma.com.br).");
        }
        if (!cookieSeguro) {
            erros.add("server.servlet.session.cookie.secure precisa ser true em produção.");
        }
        if (!erros.isEmpty()) {
            throw new IllegalStateException("Configuração de produção incompleta: " + String.join(" ", erros));
        }

        if ("local".equals(armazenamento)) {
            log.warn("Produção: imagens em disco local. Só use com disco persistente; o padrão é IMAGENS_ARMAZENAMENTO=s3.");
        }
        if (!gateway.configurado()) {
            log.warn("Produção: Mercado Pago sem Access Token; os pedidos ficarão para pagamento combinado à mão.");
        }
        if (!agente.configurado()) {
            log.warn("Produção: AGENTE_URL/AGENTE_KEY ausentes; o chat vai responder que o atendimento está fora do ar.");
        }
        log.info("Produção: configuração conferida.");
    }
}
