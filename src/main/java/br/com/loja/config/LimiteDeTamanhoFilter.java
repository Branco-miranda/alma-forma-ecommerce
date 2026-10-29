package br.com.loja.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Limita o corpo das requisições que não são envio de arquivo (JSON, formulários simples): padrão 1 MB,
 * bem acima do maior pedido real. Sem isso, um corpo enorme seria lido inteiro na memória pelo conversor
 * de JSON. Os envios de imagem (multipart) têm os próprios limites (spring.servlet.multipart.*).
 * <ul>
 *   <li>Content-Length acima do limite: 413 sem ler nada;</li>
 *   <li>sem Content-Length (corpo em partes): a leitura para no limite, e o JSON cortado vira 400.</li>
 * </ul>
 * Roda antes da segurança, para recusar cedo.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LimiteDeTamanhoFilter extends OncePerRequestFilter {

    private final long limite;

    public LimiteDeTamanhoFilter(SegurancaProperties propriedades) {
        this.limite = propriedades.tamanhoMaximoRequisicao().toBytes();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String tipo = request.getContentType();
        return tipo != null && tipo.toLowerCase().startsWith(MediaType.MULTIPART_FORM_DATA_VALUE);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > limite) {
            response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"erro\": \"Requisição grande demais.\"}");
            return;
        }
        chain.doFilter(new CorpoLimitado(request, limite), response);
    }

    /** Entrega no máximo {@code limite} bytes do corpo; depois disso, fim de arquivo. */
    private static final class CorpoLimitado extends HttpServletRequestWrapper {

        private final long limite;
        private ServletInputStream entrada;

        CorpoLimitado(HttpServletRequest request, long limite) {
            super(request);
            this.limite = limite;
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String charset = getCharacterEncoding() == null ? StandardCharsets.UTF_8.name() : getCharacterEncoding();
            return new BufferedReader(new InputStreamReader(getInputStream(), charset));
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (entrada == null) {
                ServletInputStream original = super.getInputStream();
                entrada = new ServletInputStream() {
                    private long lidos;

                    @Override
                    public int read() throws IOException {
                        if (lidos >= limite) {
                            return -1;
                        }
                        int b = original.read();
                        if (b >= 0) {
                            lidos++;
                        }
                        return b;
                    }

                    @Override
                    public int read(byte[] destino, int inicio, int tamanho) throws IOException {
                        if (lidos >= limite) {
                            return -1;
                        }
                        int lidosAgora = original.read(destino, inicio, (int) Math.min(tamanho, limite - lidos));
                        if (lidosAgora > 0) {
                            lidos += lidosAgora;
                        }
                        return lidosAgora;
                    }

                    @Override
                    public boolean isFinished() {
                        return lidos >= limite || original.isFinished();
                    }

                    @Override
                    public boolean isReady() {
                        return original.isReady();
                    }

                    @Override
                    public void setReadListener(ReadListener listener) {
                        original.setReadListener(listener);
                    }
                };
            }
            return entrada;
        }
    }
}
