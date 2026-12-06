package br.com.devleo.partecerta.web;

import java.io.IOException;
import java.time.Duration;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serve o frontend (build do Vite copiado para {@code classpath:/static} na imagem Docker) na mesma origem da API,
 * que é o que o cookie de sessão e o CSRF esperam.
 *
 * <ul>
 *   <li>{@code /assets/**}: arquivos com hash no nome; nunca mudam, então ficam em cache por um ano.</li>
 *   <li>Qualquer outro caminho que não seja um arquivo vira o {@code index.html}, sem cache, para o React Router
 *       cuidar da rota ({@code /pessoas}, {@code /compras/12}...). Caminhos de {@code /api} ficam de fora e
 *       continuam dando 404 em JSON.</li>
 * </ul>
 *
 * Em desenvolvimento não há {@code static/} (o Vite serve o frontend), e nada disso entra em ação.
 */
@Configuration
public class FrontendConfig implements WebMvcConfigurer {

    private static final String STATIC = "classpath:/static/";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(STATIC + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());

        registry.addResourceHandler("/**")
                .addResourceLocations(STATIC)
                .setCacheControl(CacheControl.noCache())
                .resourceChain(true)
                .addResolver(new SpaFallbackResolver());
    }

    /** Arquivo pedido, se existir; senão o index.html. Nunca para caminhos da API ou do Actuator. */
    static class SpaFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            if (resourcePath.startsWith("api/") || resourcePath.equals("api") || resourcePath.startsWith("actuator")) {
                return null;
            }
            // "" (a raiz) e caminhos terminados em "/" são pastas: vão para o index.html
            if (!resourcePath.isEmpty() && !resourcePath.endsWith("/")) {
                Resource requested = location.createRelative(resourcePath);
                if (requested.exists() && requested.isReadable()) {
                    return requested;
                }
            }
            // caminho com extensão (ex.: /favicon.png que não existe) é arquivo de verdade: 404, não index.html
            if (resourcePath.substring(resourcePath.lastIndexOf('/') + 1).contains(".")) {
                return null;
            }
            Resource index = new ClassPathResource("static/index.html");
            return index.exists() ? index : null;
        }
    }
}
