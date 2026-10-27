package br.com.loja.frete;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

/**
 * A caixa que vai para a transportadora: peso total, medidas em cm (comprimento ≥ largura ≥ altura)
 * e valor declarado (seguro). Também serve de chave do cache de cotações.
 */
public record Pacote(int pesoGramas, BigDecimal comprimentoCm, BigDecimal larguraCm, BigDecimal alturaCm,
                     BigDecimal valorDeclarado) {

    /** Um produto já embalado (medidas de uma unidade) e quantas unidades vão. */
    public record Volume(int pesoGramas, BigDecimal comprimentoCm, BigDecimal larguraCm, BigDecimal alturaCm,
                         int quantidade) {
    }

    /**
     * Regra da caixa para vários itens: <b>empilhar</b>. Cada embalagem é deitada sobre a maior face
     * (a menor medida vira a altura) e as unidades são empilhadas umas sobre as outras:
     * <ul>
     *   <li>peso = soma dos pesos × quantidades;</li>
     *   <li>comprimento = o maior comprimento entre os itens;</li>
     *   <li>largura = a maior largura entre os itens;</li>
     *   <li>altura = soma das alturas × quantidades.</li>
     * </ul>
     * No fim, as três medidas são reordenadas (a maior vira o comprimento). É uma estimativa
     * conservadora: a caixa real costuma ser menor.
     */
    public static Pacote empilhar(List<Volume> volumes, BigDecimal valorDeclarado) {
        int peso = 0;
        BigDecimal comprimento = BigDecimal.ZERO;
        BigDecimal largura = BigDecimal.ZERO;
        BigDecimal altura = BigDecimal.ZERO;
        for (Volume v : volumes) {
            BigDecimal[] medidas = ordenadas(v.comprimentoCm(), v.larguraCm(), v.alturaCm());
            peso += v.pesoGramas() * v.quantidade();
            comprimento = comprimento.max(medidas[0]);
            largura = largura.max(medidas[1]);
            altura = altura.add(medidas[2].multiply(BigDecimal.valueOf(v.quantidade())));
        }
        BigDecimal[] caixa = ordenadas(comprimento, largura, altura);
        return new Pacote(peso, umaCasa(caixa[0]), umaCasa(caixa[1]), umaCasa(caixa[2]),
                valorDeclarado.setScale(2, RoundingMode.HALF_UP));
    }

    /** Peso em kg, como o Melhor Envio pede. */
    public BigDecimal pesoKg() {
        return BigDecimal.valueOf(pesoGramas).movePointLeft(3);
    }

    private static BigDecimal[] ordenadas(BigDecimal a, BigDecimal b, BigDecimal c) {
        BigDecimal[] medidas = {a, b, c};
        Arrays.sort(medidas, (x, y) -> y.compareTo(x));
        return medidas;
    }

    /** Escala fixa: 10 e 10.0 viram a mesma chave no cache. */
    private static BigDecimal umaCasa(BigDecimal valor) {
        return valor.setScale(1, RoundingMode.HALF_UP);
    }
}
