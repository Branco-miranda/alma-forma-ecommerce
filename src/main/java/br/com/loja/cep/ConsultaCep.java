package br.com.loja.cep;

import java.util.Optional;

/**
 * Consulta de endereço pelo CEP, feita pelo back-end (a vitrine nunca chama o serviço externo
 * direto). Hoje a implementação usa o ViaCEP; trocar de provedor é escrever outra implementação.
 */
public interface ConsultaCep {

    /**
     * @param cep só os 8 dígitos
     * @return o endereço, ou vazio se o CEP não existe
     * @throws CepIndisponivelException se o serviço não respondeu (o cliente preenche à mão)
     */
    Optional<EnderecoCep> consultar(String cep);

    record EnderecoCep(String cep, String logradouro, String bairro, String cidade, String uf) {
    }
}
