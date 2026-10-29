package br.com.loja.armazenamento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Grava as imagens numa pasta do disco local e as serve em /imagens/** (ver WebConfig).
 *
 * <p><b>Só serve para desenvolvimento ou para um servidor com disco persistente.</b> Em muitas
 * hospedagens (contêineres, PaaS) o disco é apagado a cada deploy/reinício, e as fotos sumiriam.
 * Em produção, use loja.imagens.tipo=s3 ({@link ArmazenamentoS3Imagens}, ver README).
 */
@Component
@ConditionalOnProperty(name = "loja.imagens.tipo", havingValue = "local", matchIfMissing = true)
public class ArmazenamentoLocalImagens implements ArmazenamentoImagens {

    private static final Logger log = LoggerFactory.getLogger(ArmazenamentoLocalImagens.class);

    public static final String PREFIXO_URL = "/imagens/";

    private final Path raiz;

    public ArmazenamentoLocalImagens(ImagensProperties propriedades) {
        this.raiz = propriedades.diretorio().toAbsolutePath().normalize();
        try {
            Files.createDirectories(raiz);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta de imagens: " + raiz, e);
        }
        log.info("Imagens gravadas em disco local: {}", raiz);
    }

    @Override
    public void salvar(String chave, InputStream conteudo) {
        Path destino = resolver(chave);
        try {
            Files.createDirectories(destino.getParent());
            Files.copy(conteudo, destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ArmazenamentoException("Falha ao gravar a imagem " + chave, e);
        }
    }

    @Override
    public byte[] ler(String chave) {
        try {
            return Files.readAllBytes(resolver(chave));
        } catch (IOException e) {
            throw new ArmazenamentoException("Falha ao ler a imagem " + chave, e);
        }
    }

    @Override
    public boolean existe(String chave) {
        return Files.isRegularFile(resolver(chave));
    }

    @Override
    public void remover(String chave) {
        try {
            Files.deleteIfExists(resolver(chave));
        } catch (IOException e) {
            // Um arquivo órfão no disco não deve impedir a operação no banco; só registramos.
            log.warn("Não foi possível remover a imagem {}: {}", chave, e.getMessage());
        }
    }

    @Override
    public String urlPublica(String chave) {
        return PREFIXO_URL + chave;
    }

    public Path getRaiz() {
        return raiz;
    }

    /**
     * Converte a chave em caminho dentro da pasta raiz. As chaves são geradas pelo sistema, mas a
     * verificação impede, por garantia, que "../" escape da pasta (path traversal).
     */
    private Path resolver(String chave) {
        Path caminho = raiz.resolve(chave).normalize();
        if (!caminho.startsWith(raiz)) {
            throw new IllegalArgumentException("Chave de imagem inválida: " + chave);
        }
        return caminho;
    }
}
