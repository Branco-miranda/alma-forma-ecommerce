package br.com.loja.armazenamento;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

/**
 * Configuração das imagens (loja.imagens.* no application.properties).
 *
 * @param diretorio     pasta onde o ArmazenamentoLocalImagens grava os arquivos (e de onde a migração lê)
 * @param tamanhoMaximo tamanho máximo de cada arquivo (ex.: 5MB)
 * @param maxPorProduto quantidade máxima de imagens por produto
 * @param tipo          "local" (disco, padrão) ou "s3" (serviço externo compatível com S3)
 * @param s3            dados do serviço S3, usados quando tipo = s3
 */
@ConfigurationProperties(prefix = "loja.imagens")
public record ImagensProperties(Path diretorio, DataSize tamanhoMaximo, int maxPorProduto, String tipo, S3 s3) {

    /**
     * Dois buckets, porque vários provedores (ex.: Cloudflare R2) só deixam um bucket inteiro público, não uma
     * pasta: as fotos de produtos ficam no público, e as imagens enviadas por clientes no privado.
     *
     * @param endpoint      endereço da API S3 do provedor (vazio = AWS S3 da região)
     * @param regiao        região (R2 usa "auto")
     * @param bucketPublico bucket das fotos de produtos (leitura pública liberada no provedor)
     * @param bucketPrivado bucket das imagens de encomendas (sem acesso público)
     * @param chaveAcesso   Access Key ID
     * @param chaveSecreta  Secret Access Key
     * @param urlPublica    endereço público do bucket público (domínio próprio ou do provedor), sem barra no fim
     * @param caminhoNoEndereco true = bucket no caminho (endpoint/bucket/chave), exigido pelo MinIO
     */
    public record S3(String endpoint, String regiao, String bucketPublico, String bucketPrivado, String chaveAcesso,
                     String chaveSecreta, String urlPublica, boolean caminhoNoEndereco) {
    }
}
