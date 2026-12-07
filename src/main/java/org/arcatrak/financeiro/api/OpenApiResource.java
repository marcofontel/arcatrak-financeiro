package org.arcatrak.financeiro.api;

import io.swagger.v3.core.util.Json;
import io.swagger.v3.core.util.Yaml;
import io.swagger.v3.jaxrs2.Reader;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Gera o OpenAPI direto das classes JAX-RS (Reader do swagger-core), sem
 * scanning automatico de servlet/Application -- este servico nao usa
 * web.xml nem @ApplicationPath, o Jetty/Jersey sao montados a mao em Main,
 * entao a lista de recursos abaixo precisa ser mantida manualmente em
 * paralelo ao JerseyConfig.
 */
@Path("openapi")
public class OpenApiResource {

    private static final Set<Class<?>> RESOURCE_CLASSES = Set.of(
            ContratoResource.class,
            CobrancaResource.class,
            BoletoResource.class,
            PagamentoResource.class,
            StatusResource.class,
            CredencialBancariaResource.class);

    private final String json;
    private final String yaml;

    public OpenApiResource() {
        OpenAPI base = new OpenAPI()
                .info(new Info()
                        .title("arcatrak-financeiro")
                        .version("1.0")
                        .description("Contratos, cobrancas, boletos e pagamentos do Arcatrak. "
                                + "So le/escreve cadastro de cliente e veiculo via arcatrak-server -- "
                                + "nunca equipamento/comando."))
                .addServersItem(new Server().url("/api"));

        SwaggerConfiguration config = new SwaggerConfiguration()
                .openAPI(base)
                .prettyPrint(true)
                .resourceClasses(RESOURCE_CLASSES.stream().map(Class::getName).collect(Collectors.toSet()));

        OpenAPI openAPI = new Reader(config).read(RESOURCE_CLASSES);
        this.json = Json.pretty(openAPI);
        this.yaml = Yaml.pretty(openAPI);
    }

    @GET
    @Path("json")
    @Produces(MediaType.APPLICATION_JSON)
    public String json() {
        return json;
    }

    @GET
    @Path("yaml")
    @Produces("application/yaml")
    public String yaml() {
        return yaml;
    }
}
