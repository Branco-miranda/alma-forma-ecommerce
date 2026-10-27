package br.com.loja.pagamento;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Validação da assinatura dos webhooks do Mercado Pago (cabeçalho x-signature), conforme a documentação
 * "Webhooks > Validar origem da notificação":
 * <ol>
 *   <li>o cabeçalho vem como {@code ts=1704908010,v1=618c...};</li>
 *   <li>monta-se o texto {@code id:[data.id];request-id:[x-request-id];ts:[ts];}, omitindo as partes que
 *       não vieram e com o data.id em minúsculas (quando tem letras);</li>
 *   <li>calcula-se o HMAC-SHA256 desse texto com a assinatura secreta, em hexadecimal, e compara-se com v1.</li>
 * </ol>
 */
final class AssinaturaMercadoPago {

    private AssinaturaMercadoPago() {
    }

    static boolean valida(String cabecalho, String idRequisicao, String idRecurso, String segredo) {
        if (cabecalho == null || cabecalho.isBlank() || segredo == null || segredo.isBlank()) {
            return false;
        }
        String ts = null;
        String v1 = null;
        for (String parte : cabecalho.split(",")) {
            String[] chaveValor = parte.split("=", 2);
            if (chaveValor.length != 2) {
                continue;
            }
            switch (chaveValor[0].trim()) {
                case "ts" -> ts = chaveValor[1].trim();
                case "v1" -> v1 = chaveValor[1].trim();
                default -> {
                    // versões futuras da assinatura são ignoradas
                }
            }
        }
        if (ts == null || ts.isEmpty() || v1 == null || v1.isEmpty()) {
            return false;
        }
        String esperado = hmac(manifesto(idRecurso, idRequisicao, ts), segredo);
        // Comparação em tempo constante: não revela quantos caracteres bateram.
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.US_ASCII),
                v1.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    static String manifesto(String idRecurso, String idRequisicao, String ts) {
        StringBuilder texto = new StringBuilder();
        if (idRecurso != null && !idRecurso.isBlank()) {
            texto.append("id:").append(idRecurso.toLowerCase(Locale.ROOT)).append(';');
        }
        if (idRequisicao != null && !idRequisicao.isBlank()) {
            texto.append("request-id:").append(idRequisicao).append(';');
        }
        return texto.append("ts:").append(ts).append(';').toString();
    }

    private static String hmac(String texto, String segredo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 indisponível na JVM", e);
        }
    }
}
