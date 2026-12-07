package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.arcatrak.financeiro.model.CredencialBancaria;
import org.arcatrak.financeiro.origem.OrigemContratoFactory;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.stream.Collectors;

/**
 * CRUD de Contrato. Sempre clienteId + veiculoId -- nunca so clienteId
 * (secao 05 da estrategia: contrato e por veiculo, nao por cliente).
 */
@Path("financeiro/contratos")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ContratoResource {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContratoResource.class);

    private final ContratoRepository contratoRepository;
    private final CobrancaRepository cobrancaRepository;
    private final ArcatrakServerClient arcatrakServerClient;
    private final OrigemContratoFactory origemContratoFactory;

    @Inject
    public ContratoResource(
            ContratoRepository contratoRepository,
            CobrancaRepository cobrancaRepository,
            ArcatrakServerClient arcatrakServerClient,
            OrigemContratoFactory origemContratoFactory) {
        this.contratoRepository = contratoRepository;
        this.cobrancaRepository = cobrancaRepository;
        this.arcatrakServerClient = arcatrakServerClient;
        this.origemContratoFactory = origemContratoFactory;
    }

    @GET
    public List<Contrato> list(@QueryParam("veiculoId") String veiculoId) {
        if (veiculoId != null) {
            return contratoRepository.findByVeiculoId(veiculoId);
        }
        return contratoRepository.findAll();
    }

    /**
     * Visao pro painel do frontend: cada contrato local enriquecido, em
     * tempo real, com dados do arcatrak-server. Cliente e veiculo sao
     * buscados direto por uid (GET /api/clientes/uid/{uid} e
     * GET /api/veiculos/uid/{uid}), uma chamada de cada por contrato --
     * nunca carregando a colecao inteira.
     */
    @GET
    @Path("painel")
    public List<ContratoPainelItem> painel() {
        return contratoRepository.findAll().stream()
                .map(this::enriquecer)
                .collect(Collectors.toList());
    }

    private ContratoPainelItem enriquecer(Contrato contrato) {
        ClienteDto cliente = null;
        try {
            cliente = arcatrakServerClient.findClienteByUid(contrato.getClienteId());
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar o cliente {} no arcatrak-server", contrato.getClienteId(), e);
        }

        VeiculoDto veiculo = null;
        try {
            veiculo = arcatrakServerClient.findVeiculoByUid(contrato.getVeiculoId());
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar o veiculo {} no arcatrak-server", contrato.getVeiculoId(), e);
        }

        return ContratoPainelItem.builder(contrato)
                .cliente(
                        cliente != null ? cliente.getNome() : "(nao encontrado no arcatrak-server)",
                        cliente != null ? (cliente.getCnpj() != null ? cliente.getCnpj() : cliente.getCpf()) : null)
                .veiculo(
                        veiculo != null ? veiculo.getPlaca() : "(nao encontrado no arcatrak-server)",
                        veiculo != null ? veiculo.getApelido() : null,
                        veiculo != null ? veiculo.getAtivo() : null,
                        veiculo != null && veiculo.getBloqueadoPorInadimplencia())
                .build();
    }

    /**
     * Situacao financeira de cada veiculo de UM cliente: contrato, todas as
     * cobrancas (pagas/pendentes/atrasadas) e a proxima a vencer. Pensado
     * pra tela do app que lista os veiculos de um cliente e precisa mostrar
     * o que esta pago, o que esta atrasado e o proximo boleto de cada um.
     * Veiculo tambem buscado ao vivo por uid, nunca cacheado.
     */
    @GET
    @Path("cliente/{clienteId}")
    public List<VeiculoFinanceiroItem> porCliente(@PathParam("clienteId") String clienteId) {
        return origemContratoFactory.obterAdapter(clienteId).porCliente(clienteId);
    }

    @GET
    @Path("{id}")
    public Response get(@PathParam("id") long id) {
        Contrato contrato = contratoRepository.findById(id);
        if (contrato == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(contrato).build();
    }

    @POST
    public Response create(Contrato contrato) {
        if (contrato.getClienteId() == null || contrato.getVeiculoId() == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("clienteId e veiculoId sao obrigatorios").build();
        }
        if (contrato.getBanco() == null || contrato.getBanco().isBlank()) {
            contrato.setBanco(CredencialBancaria.BANCO_MANUAL);
        } else if (!CredencialBancaria.BANCOS_VALIDOS.contains(contrato.getBanco())) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("banco invalido: '" + contrato.getBanco() + "'. Use um de "
                            + CredencialBancaria.BANCOS_VALIDOS)
                    .build();
        }
        contrato.setStatus(Contrato.STATUS_ATIVO);
        long id = contratoRepository.insert(contrato);
        contrato.setId(id);
        return Response.ok(contrato).build();
    }

    @POST
    @Path("{id}/cancelar")
    public Response cancelar(@PathParam("id") long id) {
        contratoRepository.updateStatus(id, Contrato.STATUS_CANCELADO);
        return Response.noContent().build();
    }
}
