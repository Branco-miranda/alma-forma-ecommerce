package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.time.Duration;
import java.util.List;

/**
 * Proteções gerais (loja.seguranca.* no application.properties).
 *
 * @param loginFalhasPorEmail       tentativas erradas seguidas, para um mesmo e-mail, antes do bloqueio
 * @param loginFalhasPorIp          tentativas erradas, de um mesmo IP (qualquer e-mail), antes do bloqueio
 * @param loginJanela               período em que as tentativas erradas são somadas
 * @param loginBloqueio             quanto tempo o e-mail ou o IP fica bloqueado
 * @param origensPermitidas         origens aceitas em requisições de outro domínio (CORS); só a própria loja
 * @param tamanhoMaximoRequisicao   corpo máximo de uma requisição que não é envio de arquivo (JSON)
 */
@ConfigurationProperties(prefix = "loja.seguranca")
public record SegurancaProperties(int loginFalhasPorEmail, int loginFalhasPorIp, Duration loginJanela,
                                  Duration loginBloqueio, List<String> origensPermitidas,
                                  DataSize tamanhoMaximoRequisicao) {
}
