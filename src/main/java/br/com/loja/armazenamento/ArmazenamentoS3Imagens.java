package br.com.loja.armazenamento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;

/**
 * Imagens num serviço compatível com S3 (Cloudflare R2, Backblaze B2, AWS S3, MinIO), ligado com
 * loja.imagens.tipo=s3. O disco do servidor deixa de importar: deploy ou reinício não apagam nada.
 * <ul>
 *   <li>Fotos de produtos ("produtos/...") vão para o bucket PÚBLICO e o navegador as baixa direto do
 *       endereço público dele (loja.imagens.s3.url-publica), sem passar pela loja.</li>
 *   <li>Imagens de encomendas (fotos enviadas por clientes) vão para o bucket PRIVADO e só o admin as vê,
 *       lidas pela loja na rota com login. Dois buckets porque vários provedores só tornam público o
 *       bucket inteiro.</li>
 * </ul>
 * As chaves são as mesmas do disco local, então o banco não muda ao trocar de armazenamento.
 * Credenciais só por variáveis de ambiente; nunca vão para o log.
 */
@Component
@ConditionalOnProperty(name = "loja.imagens.tipo", havingValue = "s3")
public class ArmazenamentoS3Imagens implements ArmazenamentoImagens, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(ArmazenamentoS3Imagens.class);
    /** Cada foto tem nome único (UUID) e nunca é sobrescrita: o navegador pode guardar por 1 ano. */
    private static final String CACHE_PUBLICO = "public, max-age=31536000, immutable";
    private static final String CACHE_PRIVADO = "private, no-store";

    private final S3Client cliente;
    private final String bucketPublico;
    private final String bucketPrivado;
    private final String urlPublica;

    public ArmazenamentoS3Imagens(ImagensProperties propriedades) {
        ImagensProperties.S3 config = propriedades.s3();
        if (config == null) {
            throw new IllegalStateException("loja.imagens.tipo=s3 exige as variáveis S3_* (ver README).");
        }
        this.bucketPublico = exigir(config.bucketPublico(), "S3_BUCKET_PUBLICO");
        this.bucketPrivado = exigir(config.bucketPrivado(), "S3_BUCKET_PRIVADO");
        this.urlPublica = exigir(config.urlPublica(), "S3_URL_PUBLICA").replaceAll("/+$", "");
        if (bucketPublico.equals(bucketPrivado)) {
            throw new IllegalStateException("S3_BUCKET_PUBLICO e S3_BUCKET_PRIVADO precisam ser buckets diferentes: "
                    + "as imagens de encomendas não podem ficar num bucket público.");
        }
        S3ClientBuilder construtor = S3Client.builder()
                .httpClient(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(5))
                        .socketTimeout(Duration.ofSeconds(30))
                        .build())
                .region(Region.of(config.regiao() == null || config.regiao().isBlank() ? "us-east-1" : config.regiao().trim()))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(
                        exigir(config.chaveAcesso(), "S3_ACCESS_KEY"), exigir(config.chaveSecreta(), "S3_SECRET_KEY"))))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(config.caminhoNoEndereco()).build())
                // Os checksums novos que o SDK manda por padrão não são aceitos por todos os compatíveis (R2, B2):
                // só quando a operação exige.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        if (config.endpoint() != null && !config.endpoint().isBlank()) {
            construtor.endpointOverride(URI.create(config.endpoint().trim()));
        }
        this.cliente = construtor.build();
        log.info("Imagens no S3: bucket público {} e bucket privado {}.", bucketPublico, bucketPrivado);
    }

    @Override
    public void salvar(String chave, InputStream conteudo) {
        validar(chave);
        boolean publica = chave.startsWith(PREFIXO_PUBLICO);
        try {
            byte[] bytes = conteudo.readAllBytes();
            cliente.putObject(r -> r.bucket(bucket(chave)).key(chave).contentType(tipo(chave))
                    .cacheControl(publica ? CACHE_PUBLICO : CACHE_PRIVADO), RequestBody.fromBytes(bytes));
        } catch (IOException | SdkException e) {
            throw new ArmazenamentoException("Falha ao gravar a imagem " + chave, e);
        }
    }

    @Override
    public byte[] ler(String chave) {
        validar(chave);
        try {
            return cliente.getObjectAsBytes(r -> r.bucket(bucket(chave)).key(chave)).asByteArray();
        } catch (SdkException e) {
            throw new ArmazenamentoException("Falha ao ler a imagem " + chave, e);
        }
    }

    @Override
    public boolean existe(String chave) {
        validar(chave);
        try {
            cliente.headObject(r -> r.bucket(bucket(chave)).key(chave));
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            throw new ArmazenamentoException("Falha ao consultar a imagem " + chave, e);
        } catch (SdkException e) {
            throw new ArmazenamentoException("Falha ao consultar a imagem " + chave, e);
        }
    }

    @Override
    public void remover(String chave) {
        validar(chave);
        try {
            cliente.deleteObject(r -> r.bucket(bucket(chave)).key(chave));
        } catch (SdkException e) {
            // Um arquivo órfão no bucket não deve impedir a operação no banco; só registramos.
            log.warn("Não foi possível remover a imagem {} do S3: {}", chave, e.getClass().getSimpleName());
        }
    }

    @Override
    public String urlPublica(String chave) {
        return urlPublica + "/" + chave;
    }

    @Override
    public void destroy() {
        cliente.close();
    }

    private String bucket(String chave) {
        return chave.startsWith(PREFIXO_PUBLICO) ? bucketPublico : bucketPrivado;
    }

    /** As chaves são geradas pelo sistema; a conferência é só uma garantia a mais. */
    private static void validar(String chave) {
        if (chave == null || chave.isBlank() || chave.startsWith("/") || chave.contains("..") || chave.contains("\\")) {
            throw new IllegalArgumentException("Chave de imagem inválida: " + chave);
        }
    }

    private static String tipo(String chave) {
        String nome = chave.toLowerCase(Locale.ROOT);
        if (nome.endsWith(".jpg") || nome.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (nome.endsWith(".png")) {
            return "image/png";
        }
        if (nome.endsWith(".webp")) {
            return "image/webp";
        }
        return "application/octet-stream";
    }

    private static String exigir(String valor, String variavel) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("loja.imagens.tipo=s3 exige a variável " + variavel + " (ver README).");
        }
        return valor.trim();
    }
}
