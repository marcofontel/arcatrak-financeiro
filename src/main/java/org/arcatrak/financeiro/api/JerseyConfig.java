package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.server.ResourceConfig;

public class JerseyConfig extends ResourceConfig {

    @Inject
    public JerseyConfig(
            ContratoResource contratoResource,
            CobrancaResource cobrancaResource,
            BoletoResource boletoResource,
            PagamentoResource pagamentoResource,
            StatusResource statusResource,
            CredencialBancariaResource credencialBancariaResource,
            AsaasWebhookResource asaasWebhookResource,
            GestorResource gestorResource,
            GestorChecagemResource gestorChecagemResource,
            InadimplenciaResource inadimplenciaResource,
            OpenApiResource openApiResource,
            SwaggerUiResource swaggerUiResource,
            DocsAuthFilter docsAuthFilter,
            CorsFilter corsFilter) {
        register(JacksonFeature.class);
        register(ObjectMapperProvider.class);
        register(corsFilter);
        register(contratoResource);
        register(cobrancaResource);
        register(boletoResource);
        register(pagamentoResource);
        register(statusResource);
        register(credencialBancariaResource);
        register(asaasWebhookResource);
        register(gestorResource);
        register(gestorChecagemResource);
        register(inadimplenciaResource);
        register(openApiResource);
        register(swaggerUiResource);
        register(docsAuthFilter);
    }
}
