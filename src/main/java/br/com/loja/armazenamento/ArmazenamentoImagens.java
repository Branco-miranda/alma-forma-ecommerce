package br.com.loja.armazenamento;

import java.io.InputStream;

/**
 * Onde os arquivos de imagem ficam guardados. O resto do sistema só conhece esta interface:
 * {@link ArmazenamentoLocalImagens} (disco, padrão) ou {@link ArmazenamentoS3Imagens} (serviço compatível
 * com S3), escolhidos por loja.imagens.tipo, sem mexer em services, controllers ou banco.
 *
 * <p>Uma "chave" é o caminho lógico do arquivo (ex.: "produtos/12/abc.webp"); é ela que vai
 * para o banco, e não a URL. Só as chaves que começam com {@link #PREFIXO_PUBLICO} são servidas
 * publicamente; as demais (ex.: "encomendas/...", fotos enviadas por clientes) só são lidas pelo
 * back-end, com {@link #ler}.
 */
public interface ArmazenamentoImagens {

    String PREFIXO_PUBLICO = "produtos/";

    /** Grava o conteúdo na chave informada. Lança ArmazenamentoException se falhar. */
    void salvar(String chave, InputStream conteudo);

    /** Lê o arquivo inteiro. Lança ArmazenamentoException se não existir ou falhar. */
    byte[] ler(String chave);

    /** True se já existe um arquivo nessa chave (usado pela migração para não copiar duas vezes). */
    boolean existe(String chave);

    /** Remove o arquivo. Não falha se ele já não existir. */
    void remover(String chave);

    /** URL pela qual o navegador baixa a imagem. Só faz sentido para chaves públicas. */
    String urlPublica(String chave);
}
