package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.model.CredencialBancaria;
import org.arcatrak.financeiro.repository.CredencialBancariaRepository;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Cadastro de credenciais bancarias (Itau/Bradesco/BB) pelo frontend, sem
 * precisar editar application.properties nem reiniciar o servico. "ativo" e
 * independente por banco (nao exclusivo) -- {banco}/ativar e {banco}/desativar
 * ligam/desligam so aquele banco, sem afetar os outros. Cada Contrato guarda
 * o banco que ele usa; PaymentProviderFactory.getProvider(banco) exige que o
 * banco escolhido esteja com credencial cadastrada E ativa.
 *
 * client_secret e cert_password nunca voltam em texto claro nas respostas
 * (CredencialBancariaView so informa se estao configurados). Um PUT com
 * esses campos em branco/nulos NAO apaga o valor ja salvo -- so um PUT com
 * um valor novo de fato substitui.
 */
@Path("financeiro/credenciais-bancarias")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CredencialBancariaResource {

    private final CredencialBancariaRepository repository;

    @Inject
    public CredencialBancariaResource(CredencialBancariaRepository repository) {
        this.repository = repository;
    }

    @GET
    public List<CredencialBancariaView> listar() {
        return repository.findAll().stream()
                .map(CredencialBancariaView::from)
                .collect(Collectors.toList());
    }

    @GET
    @Path("ativo")
    public Response ativo() {
        CredencialBancaria ativo = repository.findAtivo();
        if (ativo == null) {
            return Response.ok(viewManualPadrao()).build();
        }
        return Response.ok(CredencialBancariaView.from(ativo)).build();
    }

    @GET
    @Path("{banco}")
    public Response get(@PathParam("banco") String banco) {
        Response erro = validarBanco(banco);
        if (erro != null) {
            return erro;
        }
        CredencialBancaria credencial = repository.findByBanco(banco);
        if (credencial == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(CredencialBancariaView.from(credencial)).build();
    }

    @PUT
    @Path("{banco}")
    public Response salvar(@PathParam("banco") String banco, CredencialBancaria credencial) {
        Response erro = validarBanco(banco);
        if (erro != null) {
            return erro;
        }

        CredencialBancaria existente = repository.findByBanco(banco);
        credencial.setBanco(banco);

        // Nao deixa um PUT com secret/senha em branco apagar o que ja tava salvo.
        if (isBlank(credencial.getClientSecret()) && existente != null) {
            credencial.setClientSecret(existente.getClientSecret());
        }
        if (isBlank(credencial.getCertPassword()) && existente != null) {
            credencial.setCertPassword(existente.getCertPassword());
        }
        if (isBlank(credencial.getWebhookAuthToken()) && existente != null) {
            credencial.setWebhookAuthToken(existente.getWebhookAuthToken());
        }
        // Mantem o "ativo" atual (esse campo so muda via POST {banco}/ativar).
        credencial.setAtivo(existente != null && existente.isAtivo());

        aplicarDefaultsSeNovo(banco, credencial, existente);

        repository.salvar(credencial);
        return Response.ok(CredencialBancariaView.from(repository.findByBanco(banco))).build();
    }

    @POST
    @Path("{banco}/ativar")
    public Response ativar(@PathParam("banco") String banco) {
        Response erro = validarBanco(banco);
        if (erro != null) {
            return erro;
        }
        try {
            repository.ativar(banco);
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST).entity(e.getMessage()).build();
        }
        return Response.ok(CredencialBancariaView.from(repository.findByBanco(banco))).build();
    }

    /** Simetrico a {banco}/ativar -- desliga esse banco especifico (nao mexe nos outros). */
    @POST
    @Path("{banco}/desativar")
    public Response desativar(@PathParam("banco") String banco) {
        Response erro = validarBanco(banco);
        if (erro != null) {
            return erro;
        }
        try {
            repository.desativar(banco);
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST).entity(e.getMessage()).build();
        }
        return Response.ok(CredencialBancariaView.from(repository.findByBanco(banco))).build();
    }

    private Response validarBanco(String banco) {
        if (!CredencialBancaria.BANCOS_VALIDOS.contains(banco)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("banco invalido: '" + banco + "'. Use um de " + CredencialBancaria.BANCOS_VALIDOS)
                    .build();
        }
        return null;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** So preenche defaults conhecidos (secao 08 da estrategia) na primeira vez que o banco e cadastrado. */
    private void aplicarDefaultsSeNovo(String banco, CredencialBancaria c, CredencialBancaria existente) {
        if (existente != null) {
            return;
        }
        switch (banco) {
            case CredencialBancaria.BANCO_ITAU:
                if (isBlank(c.getBaseUrl())) c.setBaseUrl("https://boletos.cloud.itau.com.br");
                if (isBlank(c.getTokenUrl())) c.setTokenUrl("https://sts.itau.com.br/api/oauth/token");
                if (isBlank(c.getCarteira())) c.setCarteira("109");
                break;
            case CredencialBancaria.BANCO_BB:
                if (isBlank(c.getBaseUrl())) c.setBaseUrl("https://api.bb.com.br/cobrancas/v2");
                if (isBlank(c.getTokenUrl())) c.setTokenUrl("https://oauth.bb.com.br/oauth/token");
                if (isBlank(c.getCarteira())) c.setCarteira("17");
                if (isBlank(c.getVariacaoCarteira())) c.setVariacaoCarteira("035");
                break;
            case CredencialBancaria.BANCO_ASAAS:
                // API key (client_secret) e o token do webhook (webhook_auth_token) sao
                // gerados manualmente no painel do Asaas -- so o base_url tem default
                // seguro aqui (sandbox, pra evitar cobranca real por engano ate o time
                // decidir trocar pra producao explicitamente).
                if (isBlank(c.getBaseUrl())) c.setBaseUrl("https://api-sandbox.asaas.com/v3");
                break;
            default:
                // bradesco/manual: sem defaults publicos confirmados (ver ArcatrakServerClient/estrategia).
        }
    }

    /** Nenhum banco cadastrado ainda esta marcado como ativo -- Fase 1 (ManualPaymentProvider) e o default. */
    private CredencialBancariaView viewManualPadrao() {
        CredencialBancaria c = new CredencialBancaria();
        c.setBanco(CredencialBancaria.BANCO_MANUAL);
        c.setAtivo(true);
        return CredencialBancariaView.from(c);
    }
}
