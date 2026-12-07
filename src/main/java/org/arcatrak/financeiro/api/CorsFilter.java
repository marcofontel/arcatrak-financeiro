package org.arcatrak.financeiro.api;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

/**
 * Libera chamadas cross-origin (CORS) pra toda a API do arcatrak-financeiro,
 * pra permitir que o arcatrak-web (hospedado em outro dominio, via Firebase
 * Hosting) consiga chamar esses endpoints direto do navegador.
 *
 * Reflete a origem da propria requisicao (Access-Control-Allow-Origin: <origin>)
 * em vez de travar numa lista fixa de dominios, ja que hoje a API nao usa
 * cookie/sessao nem tem autenticacao propria (ver DocsAuthFilter, que so se
 * aplica a /docs e /openapi) -- entao nao ha sessao de navegador pra proteger
 * de outra origem.
 *
 * @PreMatching faz o metodo abaixo rodar ANTES do roteamento pra um recurso,
 * entao um preflight (OPTIONS) recebe 200 na hora, sem precisar de nenhum
 * metodo Java mapeado pra OPTIONS em cada endpoint. O abortWith nao impede
 * o ContainerResponseFilter de rodar depois -- e nele que os headers de CORS
 * sao de fato adicionados, tanto pro preflight quanto pra resposta real de
 * qualquer requisicao (GET/POST/PUT/DELETE).
 */
@Provider
@PreMatching
public class CorsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final String ALLOWED_METHODS = "GET, POST, PUT, DELETE, OPTIONS";
    private static final String ALLOWED_HEADERS = "Content-Type, Authorization, asaas-access-token";

    @Override
    public void filter(ContainerRequestContext requestContext) {
        if ("OPTIONS".equalsIgnoreCase(requestContext.getMethod())) {
            requestContext.abortWith(Response.ok().build());
        }
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        String origin = requestContext.getHeaderString("Origin");
        if (origin == null) {
            return;
        }
        responseContext.getHeaders().putSingle("Access-Control-Allow-Origin", origin);
        responseContext.getHeaders().putSingle("Vary", "Origin");
        responseContext.getHeaders().putSingle("Access-Control-Allow-Methods", ALLOWED_METHODS);
        responseContext.getHeaders().putSingle("Access-Control-Allow-Headers", ALLOWED_HEADERS);
        responseContext.getHeaders().putSingle("Access-Control-Max-Age", "3600");
    }
}
