package org.arcatrak.financeiro.api;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;

import java.io.InputStream;

/**
 * Serve o Swagger UI (webjar org.webjars:swagger-ui) direto do jar, sem
 * depender de CDN nem de um segundo ServletContextHandler em Main -- os
 * assets viajam pelo mesmo servlet Jersey montado em "/api/*". A pagina em
 * index() e escrita a mao (nao o index.html do webjar) so pra apontar pro
 * nosso /api/openapi/json em vez do petstore de exemplo.
 *
 * Todo texto (HTML/JS/CSS) e servido com charset=UTF-8 explicito -- sem
 * isso o navegador cai num charset de fallback (Latin-1/Windows-1252) pra
 * decodificar o bundle.js minificado, que tem caracteres UTF-8 multibyte
 * legitimos (aspas curvas etc. nos comentarios de licenca), e isso vira
 * mojibake (ex: aparece um "€" onde nao devia) e quebra a sintaxe do JS.
 */
@Path("docs")
public class SwaggerUiResource {

    private static final String WEBJAR_VERSION = "5.17.14";
    private static final String WEBJAR_BASE = "META-INF/resources/webjars/swagger-ui/" + WEBJAR_VERSION + "/";

    private static final String INDEX_HTML = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="utf-8">
                <title>arcatrak-financeiro</title>
                <link rel="stylesheet" href="/api/docs/swagger-ui.css">
            </head>
            <body>
                <div id="swagger-ui"></div>
                <script src="/api/docs/swagger-ui-bundle.js"></script>
                <script src="/api/docs/swagger-ui-standalone-preset.js"></script>
                <script>
                    window.onload = function () {
                        SwaggerUIBundle({
                            url: "/api/openapi/json",
                            dom_id: "#swagger-ui",
                            presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset],
                            layout: "StandaloneLayout"
                        });
                    };
                </script>
            </body>
            </html>
            """;

    @GET
    @Produces("text/html; charset=UTF-8")
    public String index() {
        return INDEX_HTML;
    }

    @GET
    @Path("{file}")
    public Response asset(@PathParam("file") String file) {
        InputStream stream = getClass().getClassLoader().getResourceAsStream(WEBJAR_BASE + file);
        if (stream == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        StreamingOutput output = out -> stream.transferTo(out);
        return Response.ok(output).type(mediaTypeFor(file)).build();
    }

    private String mediaTypeFor(String file) {
        if (file.endsWith(".css")) return "text/css; charset=UTF-8";
        if (file.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (file.endsWith(".png")) return "image/png";
        if (file.endsWith(".html")) return "text/html; charset=UTF-8";
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
