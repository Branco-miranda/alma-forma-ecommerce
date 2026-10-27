package br.com.loja.config;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.armazenamento.ArmazenamentoLocalImagens;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;

/**
 * Serve as fotos de produtos gravadas pelo ArmazenamentoLocalImagens em /imagens/produtos/**.
 * Só a subpasta "produtos" é pública: imagens de referência de encomendas (fotos enviadas por
 * clientes) ficam em outra subpasta e só o admin as acessa, por rota com login.
 * Quando o armazenamento for externo, as URLs apontarão para lá e esta classe pode sair.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ArmazenamentoLocalImagens armazenamentoLocal;

    public WebConfig(ArmazenamentoLocalImagens armazenamentoLocal) {
        this.armazenamentoLocal = armazenamentoLocal;
    }

    /** /admin e /admin/ abrem o painel (os arquivos ficam em static/admin/). */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // PROVISÓRIO: enquanto a vitrine não existe, a raiz do site leva ao painel.
        // Remover esta linha quando a vitrine for criada (ela vai ocupar a raiz).
        registry.addRedirectViewController("/", "/admin/index.html");
        registry.addRedirectViewController("/admin", "/admin/index.html");
        registry.addRedirectViewController("/admin/", "/admin/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String pastaPublica = armazenamentoLocal.getRaiz()
                .resolve(ArmazenamentoImagens.PREFIXO_PUBLICO).toUri().toString();
        registry.addResourceHandler(ArmazenamentoLocalImagens.PREFIXO_URL + ArmazenamentoImagens.PREFIXO_PUBLICO + "**")
                .addResourceLocations(pastaPublica.endsWith("/") ? pastaPublica : pastaPublica + "/")
                // Cada arquivo tem nome único (UUID) e nunca é sobrescrito, então o navegador
                // pode guardá-lo em cache por muito tempo.
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }
}
