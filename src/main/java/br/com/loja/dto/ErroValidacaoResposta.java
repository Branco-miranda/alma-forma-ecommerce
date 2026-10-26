package br.com.loja.dto;

import java.util.Map;

/** Erro 400 com a mensagem de cada campo inválido, para o painel mostrar ao lado do campo. */
public record ErroValidacaoResposta(String erro, Map<String, String> campos) {
}
