package br.com.loja.frete;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cotação de frete feita pelo back-end (a vitrine nunca chama o serviço externo direto). Hoje a
 * implementação usa o Melhor Envio; trocar de provedor é escrever outra implementação.
 */
public interface CotacaoTransportadora {

    /**
     * @param cepDestino só os 8 dígitos
     * @return os serviços que atendem o trecho (pode ser vazio)
     * @throws FreteIndisponivelException se o serviço não respondeu ou não está configurado
     */
    List<ServicoCotado> cotar(String cepDestino, Pacote pacote);

    /**
     * @param id        identificador do serviço no provedor (ex.: 1 = Correios PAC no Melhor Envio)
     * @param prazoDias dias úteis de transporte
     */
    record ServicoCotado(int id, String nome, String transportadora, BigDecimal preco, int prazoDias) {
    }
}
