package br.com.loja.service;

import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos de imagem aceitos. O tipo é descoberto pelos primeiros bytes do arquivo ("assinatura"),
 * e não pela extensão ou pelo Content-Type enviados pelo navegador, que podem ser forjados.
 */
public enum TipoImagem {

    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp");

    private static final byte[] ASSINATURA_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] ASSINATURA_PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MARCA = {'W', 'E', 'B', 'P'};

    private final String tipoConteudo;
    private final String extensao;

    TipoImagem(String tipoConteudo, String extensao) {
        this.tipoConteudo = tipoConteudo;
        this.extensao = extensao;
    }

    public String getTipoConteudo() {
        return tipoConteudo;
    }

    public String getExtensao() {
        return extensao;
    }

    public static Optional<TipoImagem> detectar(byte[] conteudo) {
        if (comecaCom(conteudo, 0, ASSINATURA_JPEG)) {
            return Optional.of(JPEG);
        }
        if (comecaCom(conteudo, 0, ASSINATURA_PNG)) {
            return Optional.of(PNG);
        }
        // WEBP: "RIFF" + 4 bytes de tamanho + "WEBP"
        if (comecaCom(conteudo, 0, RIFF) && comecaCom(conteudo, 8, WEBP_MARCA)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean comecaCom(byte[] conteudo, int deslocamento, byte[] assinatura) {
        return conteudo.length >= deslocamento + assinatura.length
                && Arrays.equals(conteudo, deslocamento, deslocamento + assinatura.length,
                assinatura, 0, assinatura.length);
    }
}
