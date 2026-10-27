package br.com.loja.service;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Conta prazos em dias úteis (segunda a sexta), como os Correios e as transportadoras.
 * Feriados ainda não são considerados.
 */
public final class DiasUteis {

    private DiasUteis() {
    }

    /** A data depois de {@code dias} dias úteis a partir de {@code inicio} (o próprio dia não conta). */
    public static LocalDate somar(LocalDate inicio, int dias) {
        LocalDate data = inicio;
        int restantes = dias;
        while (restantes > 0) {
            data = data.plusDays(1);
            if (ehUtil(data)) {
                restantes--;
            }
        }
        return data;
    }

    private static boolean ehUtil(LocalDate data) {
        return data.getDayOfWeek() != DayOfWeek.SATURDAY && data.getDayOfWeek() != DayOfWeek.SUNDAY;
    }
}
