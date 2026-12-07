package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.integration.gestor.GestorApiException;
import org.arcatrak.financeiro.integration.gestor.GestorClient;
import org.arcatrak.financeiro.integration.gestor.GestorCliente;
import org.arcatrak.financeiro.integration.gestor.GestorContrato;
import org.arcatrak.financeiro.integration.gestor.GestorContratoComParcelas;
import org.arcatrak.financeiro.integration.gestor.GestorLinkPagamento;
import org.arcatrak.financeiro.model.GestorConfig;
import org.arcatrak.financeiro.repository.GestorConfigRepository;
import org.arcatrak.financeiro.repository.GestorLeituraContratosRepository;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Arrays;
import java.util.List;

/**
 * Consulta ao vivo da API do Gestor (WebDataSoft) -- fonte ALTERNATIVA de
 * cliente/contrato/parcela pra clientes especificos cujo contrato vive la,
 * nao no arcatrak-financeiro. Nunca grava nada aqui, nunca mistura com
 * Contrato/Cobranca/Boleto locais nem com PaymentProviderPort/Asaas -- so
 * repassa a consulta e devolve o que o Gestor respondeu (ver GestorClient).
 *
 * documento (CPF/CNPJ) e sempre o identificador de entrada, igual a API do
 * Gestor exige -- quem usa esta tela sabe de antemao que aquele cliente
 * especifico tem contrato no Gestor (nao ha nenhuma lista local disso).
 */
@Path("financeiro/gestor")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class GestorResource {

    private final GestorConfigRepository gestorConfigRepository;
    private final GestorClient gestorClient;
    private final GestorLeituraContratosRepository leituraContratosRepository;

    @Inject
    public GestorResource(GestorConfigRepository gestorConfigRepository, GestorClient gestorClient,
                          GestorLeituraContratosRepository leituraContratosRepository) {
        this.gestorConfigRepository = gestorConfigRepository;
        this.gestorClient = gestorClient;
        this.leituraContratosRepository = leituraContratosRepository;
    }

    @GET
    @Path("config")
    public Response config() {
        return Response.ok(GestorConfigView.from(gestorConfigRepository.buscar())).build();
    }

    @PUT
    @Path("config")
    public Response salvarConfig(GestorConfig novaConfig) {
        GestorConfig existente = gestorConfigRepository.buscar();
        // Mesmo tratamento de "PUT em branco nao apaga" usado em CredencialBancaria/clientSecret.
        if (isBlank(novaConfig.getApiKey()) && existente != null) {
            novaConfig.setApiKey(existente.getApiKey());
        }
        gestorConfigRepository.salvar(novaConfig);
        return Response.ok(GestorConfigView.from(gestorConfigRepository.buscar())).build();
    }

    @GET
    @Path("clientes/{documento}")
    public Response cliente(@PathParam("documento") String documento) {
        try {
            GestorCliente cliente = gestorClient.buscarCliente(documento);
            return Response.ok(cliente).build();
        } catch (IllegalStateException e) {
            return erroConfiguracao(e);
        } catch (GestorApiException e) {
            return erroGestor(e);
        }
    }

    @GET
    @Path("clientes/{documento}/contratos")
    public Response contratos(@PathParam("documento") String documento) {
        try {
            List<GestorContrato> contratos = gestorClient.listarContratos(documento);
            return Response.ok(contratos).build();
        } catch (IllegalStateException e) {
            return erroConfiguracao(e);
        } catch (GestorApiException e) {
            return erroGestor(e);
        }
    }

    /**
     * Ultima leitura guardada dos contratos do cliente, sem consultar o
     * Gestor: {"lidoEm": ..., "contratos": [...]} ou 404 se nunca foi lido.
     */
    @GET
    @Path("clientes/{documento}/contratos/ultima-leitura")
    public Response ultimaLeitura(@PathParam("documento") String documento) {
        String docLimpo = documento == null ? "" : documento.replaceAll("\\D", "");
        GestorLeituraContratosRepository.Leitura leitura = leituraContratosRepository.buscar(docLimpo);
        if (leitura == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        java.util.Map<String, Object> corpo = new java.util.LinkedHashMap<>();
        corpo.put("lidoEm", leitura.lidoEm() != null ? leitura.lidoEm().toString() : null);
        corpo.put("contratos", leitura.contratos());
        return Response.ok(corpo).build();
    }

    /**
     * Empresas dos contratos da ultima leitura de todos os clientes, sem
     * consultar o Gestor: {"documento": ["empresa", ...], ...} -- filtro
     * "Empresa do contrato" da listagem de clientes do painel.
     */
    @GET
    @Path("contratos/empresas")
    public Response empresasPorDocumento() {
        return Response.ok(leituraContratosRepository.empresasPorDocumento()).build();
    }

    /**
     * Empresas dos contratos da ultima leitura por placa (letras e numeros,
     * maiusculo): {"ABC1D23": ["empresa", ...], ...} -- filtro "Empresa do
     * contrato" da listagem de veiculos do painel.
     */
    @GET
    @Path("contratos/empresas-por-placa")
    public Response empresasPorPlaca() {
        return Response.ok(leituraContratosRepository.empresasPorPlaca()).build();
    }

    @GET
    @Path("clientes/{documento}/contratos/{numero}/parcelas")
    public Response parcelas(
            @PathParam("documento") String documento,
            @PathParam("numero") String numero,
            @QueryParam("status") String status) {
        try {
            List<String> statusList = isBlank(status) ? null : Arrays.asList(status.split(","));
            GestorContratoComParcelas resultado = gestorClient.listarParcelas(documento, numero, statusList);
            return Response.ok(resultado).build();
        } catch (IllegalStateException e) {
            return erroConfiguracao(e);
        } catch (GestorApiException e) {
            return erroGestor(e);
        }
    }

    @POST
    @Path("clientes/{documento}/links")
    public Response gerarLink(@PathParam("documento") String documento, GerarLinkGestorRequest requisicao) {
        try {
            GestorLinkPagamento link = gestorClient.gerarLink(
                    documento,
                    requisicao != null ? requisicao.getPlotId() : null,
                    requisicao != null ? requisicao.getValidityDays() : null,
                    requisicao != null && requisicao.isSemValidade());
            return Response.status(Response.Status.CREATED).entity(link).build();
        } catch (IllegalStateException e) {
            return erroConfiguracao(e);
        } catch (GestorApiException e) {
            return erroGestor(e);
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private Response erroConfiguracao(IllegalStateException e) {
        return Response.status(409).entity(erroBody("gestor_nao_configurado", e.getMessage())).build();
    }

    private Response erroGestor(GestorApiException e) {
        return Response.status(e.getHttpStatus()).entity(erroBody(e.getCode(), e.getMessage())).build();
    }

    private java.util.Map<String, Object> erroBody(String code, String message) {
        java.util.Map<String, Object> error = new java.util.LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("error", error);
        return body;
    }
}
