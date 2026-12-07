package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.config.AppConfig;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Exige um login valido no arcatrak-server pra acessar a documentacao
 * Swagger (/api/docs/*, /api/openapi/*) do arcatrak-financeiro.
 *
 * O financeiro nao tem cadastro de usuario proprio -- delega a validacao
 * pro arcatrak-server, repassando o MESMO header Authorization que o
 * navegador mandou pra um endpoint la que (a) exige autenticacao (nao e
 * @PermitAll) e (b) nao tem nenhum efeito colateral: GET
 * /api/clientes/uid/{uid-que-nao-existe} -- so olha o WHERE, sem gravar
 * nada nem logar sessao (ao contrario de, por ex., GET /api/session/{id},
 * que loga login de usuario como efeito colateral -- por isso NAO uso
 * esse aqui).
 *
 * So o STATUS HTTP importa: 401 do arcatrak-server = credenciais invalidas,
 * qualquer outra coisa (normalmente 404, ja que o uid usado nao existe) =
 * credenciais validas. Se o arcatrak-server estiver fora do ar, falha
 * FECHADO (nega acesso) por seguranca, em vez de deixar passar.
 *
 * So se aplica a /docs e /openapi -- os endpoints de negocio (contratos,
 * cobrancas, boletos, pagamentos, status) continuam sem essa camada extra
 * por enquanto (nao foi pedido, e mudar isso e uma decisao maior sobre
 * quem pode chamar o financeiro).
 */
@Provider
public class DocsAuthFilter implements ContainerRequestFilter {

    private static final String CHECK_PATH = "/api/clientes/uid/_arcatrak_financeiro_auth_check_";

    private final String arcatrakServerBaseUrl;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Inject
    public DocsAuthFilter(AppConfig config) {
        this.arcatrakServerBaseUrl = config.getArcatrakServerBaseUrl();
    }

    @Override
    public void filter(ContainerRequestContext requestContext) {
        String path = requestContext.getUriInfo().getPath(); // relativo ao /api (raiz do Jersey)
        boolean protegido = path.equals("docs") || path.startsWith("docs/")
                || path.equals("openapi") || path.startsWith("openapi/");
        if (!protegido) {
            return;
        }

        String authHeader = requestContext.getHeaderString("Authorization");
        if (authHeader == null || authHeader.isBlank()) {
            negar(requestContext);
            return;
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(arcatrakServerBaseUrl + CHECK_PATH))
                    .header("Authorization", authHeader)
                    .GET()
                    .build();
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() == 401) {
                negar(requestContext);
            }
            // qualquer outro status (normalmente 404) = credenciais validas no arcatrak-server
        } catch (Exception e) {
            requestContext.abortWith(
                    Response.status(Response.Status.SERVICE_UNAVAILABLE)
                            .entity("Nao foi possivel validar as credenciais com o arcatrak-server agora")
                            .build());
        }
    }

    private void negar(ContainerRequestContext requestContext) {
        requestContext.abortWith(
                Response.status(Response.Status.UNAUTHORIZED)
                        .header("WWW-Authenticate", "Basic realm=\"arcatrak-financeiro docs\"")
                        .build());
    }
}
