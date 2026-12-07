package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.checagem.GestorChecagemService;
import org.arcatrak.financeiro.model.GestorChecagem;
import org.arcatrak.financeiro.model.GestorChecagemAgenda;
import org.arcatrak.financeiro.repository.GestorChecagemAgendaRepository;
import org.arcatrak.financeiro.repository.GestorChecagemRepository;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Checagem em lote do Gestor rodando no servidor (ver GestorChecagemService)
 * e a agenda da checagem automatica. empresaId vazio ou '0' = todas as
 * empresas (admin geral).
 */
@Path("financeiro/gestor/checagens")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class GestorChecagemResource {

    private static final Pattern HORARIO = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");
    private static final String HORARIO_PADRAO = "01:00";
    private static final int DIAS_PADRAO = 10;

    /** Pedido de checagem manual. clienteUids vazio = todos os clientes GESTOR da empresa. */
    public static class NovaChecagemRequest {
        private String empresaId;
        private String usuario;
        private int diasAtraso = DIAS_PADRAO;
        private List<String> clienteUids;

        public String getEmpresaId() { return empresaId; }
        public void setEmpresaId(String empresaId) { this.empresaId = empresaId; }
        public String getUsuario() { return usuario; }
        public void setUsuario(String usuario) { this.usuario = usuario; }
        public int getDiasAtraso() { return diasAtraso; }
        public void setDiasAtraso(int diasAtraso) { this.diasAtraso = diasAtraso; }
        public List<String> getClienteUids() { return clienteUids; }
        public void setClienteUids(List<String> clienteUids) { this.clienteUids = clienteUids; }
    }

    /** Bloqueio/desbloqueio feito pela tela, registrado nos itens do veiculo. */
    public static class AcaoRequest {
        private List<String> veiculoUids;
        private String acao;
        private String usuario;

        public List<String> getVeiculoUids() { return veiculoUids; }
        public void setVeiculoUids(List<String> veiculoUids) { this.veiculoUids = veiculoUids; }
        public String getAcao() { return acao; }
        public void setAcao(String acao) { this.acao = acao; }
        public String getUsuario() { return usuario; }
        public void setUsuario(String usuario) { this.usuario = usuario; }
    }

    private final GestorChecagemService service;
    private final GestorChecagemRepository repository;
    private final GestorChecagemAgendaRepository agendaRepository;

    @Inject
    public GestorChecagemResource(
            GestorChecagemService service,
            GestorChecagemRepository repository,
            GestorChecagemAgendaRepository agendaRepository) {
        this.service = service;
        this.repository = repository;
        this.agendaRepository = agendaRepository;
    }

    @GET
    @Path("agenda")
    public Response agenda(@QueryParam("empresaId") String empresaId) {
        String empresa = GestorChecagemService.normalizarEmpresa(empresaId);
        GestorChecagemAgenda agenda = agendaRepository.buscar(empresa);
        if (agenda == null) {
            agenda = new GestorChecagemAgenda();
            agenda.setEmpresaId(empresa);
            agenda.setHorario(HORARIO_PADRAO);
            agenda.setDiasAtraso(DIAS_PADRAO);
        }
        return Response.ok(agenda).build();
    }

    @PUT
    @Path("agenda")
    public Response salvarAgenda(GestorChecagemAgenda agenda) {
        if (agenda == null || agenda.getHorario() == null || !HORARIO.matcher(agenda.getHorario()).matches()) {
            return erro(400, "horario_invalido", "Horário deve estar no formato HH:mm");
        }
        if (agenda.getDiasAtraso() < 0) {
            return erro(400, "dias_invalidos", "Dias de atraso não pode ser negativo");
        }
        agenda.setEmpresaId(GestorChecagemService.normalizarEmpresa(agenda.getEmpresaId()));
        agendaRepository.salvar(agenda);
        return Response.ok(agendaRepository.buscar(agenda.getEmpresaId())).build();
    }

    @POST
    public Response iniciar(NovaChecagemRequest requisicao) {
        if (requisicao == null || requisicao.getDiasAtraso() < 0) {
            return erro(400, "pedido_invalido", "Informe os dias de atraso");
        }
        try {
            GestorChecagem checagem = service.iniciar(GestorChecagem.ORIGEM_MANUAL,
                    requisicao.getEmpresaId(), requisicao.getUsuario(), requisicao.getDiasAtraso(),
                    requisicao.getClienteUids() == null ? null : new HashSet<>(requisicao.getClienteUids()));
            return Response.status(Response.Status.ACCEPTED).entity(checagem).build();
        } catch (GestorChecagemService.ChecagemEmAndamentoException e) {
            Map<String, Object> body = erroBody("checagem_em_andamento", e.getMessage());
            body.put("checagemId", e.getChecagemId());
            return Response.status(409).entity(body).build();
        }
    }

    /** A checagem mais recente da empresa (rodando ou nao); 204 se nunca houve. */
    @GET
    @Path("atual")
    public Response atual(@QueryParam("empresaId") String empresaId) {
        GestorChecagem checagem = repository.ultima(GestorChecagemService.normalizarEmpresa(empresaId));
        return checagem == null ? Response.noContent().build() : Response.ok(checagem).build();
    }

    @GET
    public Response historico(
            @QueryParam("empresaId") String empresaId,
            @QueryParam("limite") @DefaultValue("30") int limite) {
        int limiteValido = Math.max(1, Math.min(limite, 200));
        return Response.ok(repository.listar(GestorChecagemService.normalizarEmpresa(empresaId), limiteValido))
                .build();
    }

    @GET
    @Path("{id: \\d+}")
    public Response buscar(@PathParam("id") long id) {
        GestorChecagem checagem = repository.buscar(id);
        return checagem == null
                ? erro(404, "checagem_nao_encontrada", "Checagem não encontrada")
                : Response.ok(checagem).build();
    }

    /** Itens da checagem; desde = maior id ja recebido, pra tela buscar so os novos. */
    @GET
    @Path("{id: \\d+}/itens")
    public Response itens(@PathParam("id") long id, @QueryParam("desde") @DefaultValue("0") long desde) {
        return Response.ok(repository.listarItens(id, desde)).build();
    }

    @POST
    @Path("{id: \\d+}/cancelar")
    public Response cancelar(@PathParam("id") long id) {
        return service.cancelar(id)
                ? Response.noContent().build()
                : erro(409, "checagem_nao_rodando", "Esta checagem não está em andamento");
    }

    @POST
    @Path("{id: \\d+}/acoes")
    public Response registrarAcao(@PathParam("id") long id, AcaoRequest requisicao) {
        if (requisicao == null || requisicao.getVeiculoUids() == null
                || !("bloqueado".equals(requisicao.getAcao()) || "desbloqueado".equals(requisicao.getAcao()))) {
            return erro(400, "pedido_invalido", "Informe os veículos e a ação (bloqueado ou desbloqueado)");
        }
        int itens = 0;
        for (String uid : requisicao.getVeiculoUids()) {
            itens += repository.registrarAcao(id, uid, requisicao.getAcao(), requisicao.getUsuario());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("itensAtualizados", itens);
        return Response.ok(body).build();
    }

    private Response erro(int status, String code, String message) {
        return Response.status(status).entity(erroBody(code, message)).build();
    }

    private Map<String, Object> erroBody(String code, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        return body;
    }
}
