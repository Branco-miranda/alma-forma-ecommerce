package br.com.loja.dto;

import java.util.List;

public record ErroFilamentoInsuficienteResposta(String erro, List<FaltaFilamento> faltas) {
}
