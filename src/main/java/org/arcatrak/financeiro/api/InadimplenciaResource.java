package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.integration.gestor.GestorApiException;
import org.arcatrak.financeiro.integration.gestor.GestorClient;
import org.arcatrak.financeiro.origem.OrigemContratoFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consultado pelo arcatrak-server no login de um cliente do Gestor que tem
 * veiculo bloqueado por inadimplencia: devolve o maior atraso de cada
 * veiculo, ao vivo do Gestor. A decisao de desbloquear (e os dias de
 * tolerancia) fica no arcatrak-server -- este servico continua sem escrever
 * nada la.
 *
 * Qualquer falha vira erro HTTP (nunca lista vazia), pra quem chama nunca
 * confundir "Gestor fora do ar" com "nada em atraso".
 */
@Path("financeiro/inadimplencia")
@Produces(MediaType.APPLICATION_JSON)
public class InadimplenciaResource {

    private static final Logger LOGGER = LoggerFactory.getLogger(InadimplenciaResource.class);

    /**
     * O arcatrak-server espera no maximo 8 s por esta resposta no login
     * (FinanceiroBloqueioManager.TIMEOUT_LOGIN). Com folga abaixo disso, as
     * chamadas ao Gestor saem na frente da fila e, se nao couberem, a
     * resposta e 429 na hora -- que o servidor repete sozinho depois.
     */
    private static final Duration PRAZO_LOGIN = Duration.ofSeconds(7);

    private final OrigemContratoFactory origemContratoFactory;

    @Inject
    public InadimplenciaResource(OrigemContratoFactory origemContratoFactory) {
        this.origemContratoFactory = origemContratoFactory;
    }

    /**
     * [segundoPlano] = repeticao do arcatrak-server depois que a consulta do
     * login nao coube no prazo: roda sem o [PRAZO_LOGIN], na prioridade
     * normal da fila (a mesma do app/tela). Sem isso, cliente com muitos
     * contratos (uma chamada ao Gestor por contrato) ou com o Gestor lento
     * nunca cabia nos 7 s e nunca era desbloqueado no login.
     */
    @GET
    @Path("cliente/{clienteId}")
    public Response porCliente(@PathParam("clienteId") String clienteId,
            @QueryParam("segundoPlano") @DefaultValue("false") boolean segundoPlano) {
        try {
            GestorClient.Chamada<List<InadimplenciaVeiculoItem>> consulta =
                    () -> origemContratoFactory.gestorAdapter().situacaoInadimplencia(clienteId);
            List<InadimplenciaVeiculoItem> situacao = segundoPlano
                    ? consulta.executar()
                    : GestorClient.comPrazo(PRAZO_LOGIN, consulta);
            return Response.ok(situacao).build();
        } catch (IllegalStateException e) {
            return erro(409, "gestor_nao_configurado", e.getMessage());
        } catch (IllegalArgumentException e) {
            return erro(404, "cliente_invalido", e.getMessage());
        } catch (GestorApiException e) {
            return erro(e.getHttpStatus(), e.getCode(), e.getMessage());
        } catch (Exception e) {
            LOGGER.warn("Falha ao montar a situacao de inadimplencia do cliente {}", clienteId, e);
            return erro(502, "consulta_falhou", e.getMessage());
        }
    }

    private Response erro(int status, String code, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        return Response.status(status).entity(body).build();
    }
}
