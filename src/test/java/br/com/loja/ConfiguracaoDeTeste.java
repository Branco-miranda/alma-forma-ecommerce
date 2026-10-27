package br.com.loja;

import br.com.loja.cep.CepIndisponivelException;
import br.com.loja.cep.ConsultaCep;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.Optional;

/**
 * Troca o ViaCEP por respostas fixas: os testes não dependem de internet nem de serviço externo.
 * <ul>
 *   <li>01001000 → Praça da Sé, São Paulo/SP;</li>
 *   <li>00000000 → serviço fora do ar;</li>
 *   <li>qualquer outro → CEP inexistente.</li>
 * </ul>
 */
@TestConfiguration(proxyBeanMethods = false)
public class ConfiguracaoDeTeste {

    public static final String CEP_SE = "01001000";
    public static final String CEP_FORA_DO_AR = "00000000";

    @Bean
    @Primary
    ConsultaCep consultaCepDeTeste() {
        return cep -> {
            if (CEP_FORA_DO_AR.equals(cep)) {
                throw new CepIndisponivelException("fora do ar (teste)", null);
            }
            return CEP_SE.equals(cep)
                    ? Optional.of(new ConsultaCep.EnderecoCep(cep, "Praça da Sé", "Sé", "São Paulo", "SP"))
                    : Optional.empty();
        };
    }
}
