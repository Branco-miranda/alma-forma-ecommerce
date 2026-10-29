package br.com.loja.armazenamento;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Armazenamento S3 contra um serviço S3 de verdade em Docker (Adobe S3Mock, feito para testes; aceita
 * qualquer credencial): grava, lê, apaga, separa fotos públicas das imagens de clientes, e migra as imagens
 * do disco local. O cliente é o real, com a mesma configuração da produção (assinatura, caminho, checksums).
 */
class ArmazenamentoS3ImagensTest {

    private static final String PUBLICO = "fotos-publicas";
    private static final String PRIVADO = "imagens-privadas";
    private static final String CHAVE_ACESSO = "chave-de-teste";
    private static final String CHAVE_SECRETA = "segredo-de-teste";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

    private static GenericContainer<?> s3;
    private static String endpoint;
    private static S3Client conferencia;
    private static ArmazenamentoS3Imagens armazenamento;

    @BeforeAll
    static void subirS3() {
        // Pode levar mais de 1 minuto para subir em máquinas lentas.
        s3 = new GenericContainer<>("adobe/s3mock:5.2.3").withExposedPorts(9090)
                .waitingFor(Wait.forLogMessage(".*Started S3MockApplication.*", 1).withStartupTimeout(Duration.ofMinutes(3)));
        s3.start();
        endpoint = "http://" + s3.getHost() + ":" + s3.getMappedPort(9090);
        conferencia = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(CHAVE_ACESSO, CHAVE_SECRETA)))
                .forcePathStyle(true)
                .build();
        conferencia.createBucket(r -> r.bucket(PUBLICO));
        conferencia.createBucket(r -> r.bucket(PRIVADO));
        armazenamento = new ArmazenamentoS3Imagens(propriedades(PUBLICO, PRIVADO, null));
    }

    @AfterAll
    static void pararS3() {
        if (armazenamento != null) {
            armazenamento.destroy();
            conferencia.close();
        }
        s3.stop();
    }

    @Test
    void fotoDeProdutoVaiParaOBucketPublicoComCacheLongo() {
        armazenamento.salvar("produtos/1/foto.png", new ByteArrayInputStream(PNG));

        assertThat(armazenamento.existe("produtos/1/foto.png")).isTrue();
        assertThat(armazenamento.ler("produtos/1/foto.png")).isEqualTo(PNG);
        HeadObjectResponse objeto = conferencia.headObject(r -> r.bucket(PUBLICO).key("produtos/1/foto.png"));
        assertThat(objeto.contentType()).isEqualTo("image/png");
        assertThat(objeto.cacheControl()).isEqualTo("public, max-age=31536000, immutable");
        assertThat(armazenamento.urlPublica("produtos/1/foto.png")).isEqualTo("https://fotos.exemplo.com/produtos/1/foto.png");
    }

    @Test
    void imagemDeEncomendaVaiParaOBucketPrivado() {
        armazenamento.salvar("encomendas/7/ref.webp", new ByteArrayInputStream(PNG));

        assertThat(conferencia.headObject(r -> r.bucket(PRIVADO).key("encomendas/7/ref.webp")).cacheControl())
                .isEqualTo("private, no-store");
        assertThatThrownBy(() -> conferencia.headObject(r -> r.bucket(PUBLICO).key("encomendas/7/ref.webp")))
                .isInstanceOf(NoSuchKeyException.class);
    }

    @Test
    void removerELerOQueNaoExiste() {
        armazenamento.salvar("produtos/2/apagar.jpg", new ByteArrayInputStream(PNG));
        armazenamento.remover("produtos/2/apagar.jpg");

        assertThat(armazenamento.existe("produtos/2/apagar.jpg")).isFalse();
        assertThatThrownBy(() -> armazenamento.ler("produtos/2/apagar.jpg")).isInstanceOf(ArmazenamentoException.class);
        armazenamento.remover("produtos/2/nunca-existiu.jpg"); // não falha
    }

    @Test
    void recusaChaveQueSaiDaPasta() {
        assertThatThrownBy(() -> armazenamento.salvar("../fora.png", new ByteArrayInputStream(PNG)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void configuracaoIncompletaOuComOMesmoBucketNaoSobe() {
        assertThatThrownBy(() -> new ArmazenamentoS3Imagens(propriedades(PUBLICO, PUBLICO, null)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("buckets diferentes");
        assertThatThrownBy(() -> new ArmazenamentoS3Imagens(propriedades(PUBLICO, "", null)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("S3_BUCKET_PRIVADO");
    }

    @Test
    void migraAsImagensDoDiscoUmaVezSo(@TempDir Path pasta) throws Exception {
        ArmazenamentoLocalImagens disco = new ArmazenamentoLocalImagens(propriedades(PUBLICO, PRIVADO, pasta));
        disco.salvar("produtos/9/a.png", new ByteArrayInputStream(PNG));
        disco.salvar("encomendas/9/b.png", new ByteArrayInputStream(PNG));
        List<String> chaves = List.of("produtos/9/a.png", "encomendas/9/b.png", "produtos/9/sem-arquivo.png");

        MigracaoDeImagens.Resultado primeira = MigracaoDeImagens.migrar(disco, armazenamento, chaves);
        assertThat(primeira).isEqualTo(new MigracaoDeImagens.Resultado(2, 0, 1, 0));
        assertThat(armazenamento.ler("encomendas/9/b.png")).isEqualTo(PNG);
        assertThat(conferencia.headObject(r -> r.bucket(PRIVADO).key("encomendas/9/b.png"))).isNotNull();

        // De novo: nada é copiado duas vezes, e os arquivos do disco continuam lá.
        MigracaoDeImagens.Resultado segunda = MigracaoDeImagens.migrar(disco, armazenamento, chaves);
        assertThat(segunda).isEqualTo(new MigracaoDeImagens.Resultado(0, 2, 1, 0));
        assertThat(Files.exists(pasta.resolve("produtos/9/a.png"))).isTrue();
    }

    private static ImagensProperties propriedades(String publico, String privado, Path pasta) {
        return new ImagensProperties(pasta == null ? Path.of("target/imagens-teste") : pasta, null, 10, "s3",
                new ImagensProperties.S3(endpoint, "us-east-1", publico, privado, CHAVE_ACESSO, CHAVE_SECRETA,
                        "https://fotos.exemplo.com/", true));
    }
}
