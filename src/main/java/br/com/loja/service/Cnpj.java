package br.com.loja.service;

import java.util.Locale;

/**
 * Validação e formatação de CNPJ, já no formato alfanumérico da Receita Federal (a partir de julho de
 * 2026): 12 caracteres de letras maiúsculas ou números + 2 dígitos verificadores. O cálculo do dígito é o
 * mesmo módulo 11 de sempre, com o valor de cada caractere = código ASCII − 48 (para números, o próprio
 * número), então os CNPJs só de números continuam válidos.
 */
public final class Cnpj {

    private static final int[] PESOS_1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] PESOS_2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private Cnpj() {
    }

    /** Tira pontos, barra, traço e espaços, e passa para maiúsculas. */
    public static String normalizar(String cnpj) {
        return cnpj == null ? null : cnpj.replaceAll("[\\s./-]", "").toUpperCase(Locale.ROOT);
    }

    /** {@code cnpj} já normalizado. */
    public static boolean valido(String cnpj) {
        if (cnpj == null || !cnpj.matches("[0-9A-Z]{12}[0-9]{2}") || cnpj.chars().distinct().count() == 1) {
            return false;
        }
        return digito(cnpj, PESOS_1) == cnpj.charAt(12) - '0' && digito(cnpj, PESOS_2) == cnpj.charAt(13) - '0';
    }

    /** "12ABC34501DE35" → "12.ABC.345/01DE-35". */
    public static String formatar(String cnpj) {
        if (cnpj == null || cnpj.length() != 14) {
            return cnpj;
        }
        return cnpj.substring(0, 2) + "." + cnpj.substring(2, 5) + "." + cnpj.substring(5, 8) + "/"
                + cnpj.substring(8, 12) + "-" + cnpj.substring(12);
    }

    private static int digito(String cnpj, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) {
            soma += (cnpj.charAt(i) - '0') * pesos[i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
