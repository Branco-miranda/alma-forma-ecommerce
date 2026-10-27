package br.com.loja.model;

/**
 * Regiões da tabela de frete de reserva. A região sai direto das faixas de CEP dos Correios, sem
 * consultar nenhum serviço: a reserva precisa funcionar justamente quando os serviços externos falham.
 */
public enum RegiaoFrete {
    SUDESTE("Sudeste"),
    SUL("Sul"),
    CENTRO_OESTE("Centro-Oeste"),
    NORDESTE("Nordeste"),
    NORTE("Norte");

    private final String nome;

    RegiaoFrete(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    /**
     * Faixas pelos 5 primeiros números do CEP:
     * <ul>
     *   <li>00000–39999 Sudeste (SP, RJ, ES, MG);</li>
     *   <li>40000–65999 Nordeste (BA, SE, PE, AL, PB, RN, CE, PI, MA);</li>
     *   <li>66000–69999 Norte (PA, AP, AM, RR, AC);</li>
     *   <li>70000–76799 Centro-Oeste (DF, GO);</li>
     *   <li>76800–77999 Norte (RO, TO);</li>
     *   <li>78000–79999 Centro-Oeste (MT, MS);</li>
     *   <li>80000–99999 Sul (PR, SC, RS).</li>
     * </ul>
     *
     * @param cep 8 números
     */
    public static RegiaoFrete doCep(String cep) {
        int prefixo = Integer.parseInt(cep.substring(0, 5));
        if (prefixo < 40000) {
            return SUDESTE;
        }
        if (prefixo < 66000) {
            return NORDESTE;
        }
        if (prefixo < 70000) {
            return NORTE;
        }
        if (prefixo < 76800) {
            return CENTRO_OESTE;
        }
        if (prefixo < 78000) {
            return NORTE;
        }
        if (prefixo < 80000) {
            return CENTRO_OESTE;
        }
        return SUL;
    }
}
