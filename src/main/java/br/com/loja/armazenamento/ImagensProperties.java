package br.com.loja.armazenamento;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

/**
 * Configuração das imagens (loja.imagens.* no application.properties).
 *
 * @param diretorio     pasta onde o ArmazenamentoLocalImagens grava os arquivos
 * @param tamanhoMaximo tamanho máximo de cada arquivo (ex.: 5MB)
 * @param maxPorProduto quantidade máxima de imagens por produto
 */
@ConfigurationProperties(prefix = "loja.imagens")
public record ImagensProperties(Path diretorio, DataSize tamanhoMaximo, int maxPorProduto) {
}
