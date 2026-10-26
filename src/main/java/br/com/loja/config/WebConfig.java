package br.com.loja.config;

import br.com.loja.armazenamento.ArmazenamentoLocalImagens;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;

/**
 * Serve os arquivos gravados pelo ArmazenamentoLocalImagens em /imagens/**.
 * Quando o armazenamento for externo, as URLs apontarão para lá e esta classe pode sair.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ArmazenamentoLocalImagens armazenamentoLocal;

    public WebConfig(ArmazenamentoLocalImagens armazenamentoLocal) {
        this.armazenamentoLocal = armazenamentoLocal;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String pasta = armazenamentoLocal.getRaiz().toUri().toString();
        registry.addResourceHandler(ArmazenamentoLocalImagens.PREFIXO_URL + "**")
                .addResourceLocations(pasta.endsWith("/") ? pasta : pasta + "/")
                // Cada arquivo tem nome único (UUID) e nunca é sobrescrito, então o navegador
                // pode guardá-lo em cache por muito tempo.
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }
}
