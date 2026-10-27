package br.com.loja.cep;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

/**
 * Consulta o ViaCEP (https://viacep.com.br), serviço público e gratuito. Usa o cliente HTTP do
 * próprio Spring (sem biblioteca nova) com tempo limite curto: se demorar, a vitrine deixa o cliente
 * preencher cidade e estado à mão, em vez de travar o checkout.
 */
@Component
public class ViaCepConsultaCep implements ConsultaCep {

    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(3);

    private final RestClient cliente;
    private final String url;

    public ViaCepConsultaCep(@Value("${loja.cep.url}") String url) {
        this.url = url;
        HttpClient http = HttpClient.newBuilder().connectTimeout(TEMPO_LIMITE).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(TEMPO_LIMITE);
        this.cliente = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public Optional<EnderecoCep> consultar(String cep) {
        RespostaViaCep resposta;
        try {
            resposta = cliente.get().uri(url, cep).retrieve().body(RespostaViaCep.class);
        } catch (RestClientException e) {
            throw new CepIndisponivelException("Consulta de CEP indisponível no momento.", e);
        }
        // O ViaCEP responde 200 com {"erro": "true"} quando o CEP não existe.
        if (resposta == null || resposta.erro() != null || resposta.localidade() == null) {
            return Optional.empty();
        }
        return Optional.of(new EnderecoCep(cep, vazioParaNulo(resposta.logradouro()), vazioParaNulo(resposta.bairro()),
                resposta.localidade(), resposta.uf()));
    }

    private static String vazioParaNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto;
    }

    /** Só os campos que usamos da resposta do ViaCEP. */
    record RespostaViaCep(String logradouro, String bairro, String localidade, String uf, String erro) {
    }
}
