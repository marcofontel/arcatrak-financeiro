package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.model.Boleto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.arcatrak.financeiro.origem.OrigemContratoFactory;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Boleto e sempre acessado atraves do contrato (cliente + veiculo) que o
 * originou -- ver Contrato. Este recurso serve dois consumidores com o mesmo
 * endpoint: a gestao interna (filtrando por veiculoId, ou sem filtro pra ver
 * a carteira toda) e o app do cliente (filtrando por clienteId; cada item ja
 * vem com veiculoId/veiculoPlaca pro app agrupar por veiculo).
 *
 * A autenticacao continua sendo sempre feita pelo arcatrak-server (sessao ou
 * Basic auth do usuario logado, ver ArcatrakServerClient) -- este servico
 * nunca autentica ninguem. O app mobile nao chama este endpoint direto: quem
 * chama e o arcatrak-server, ja autenticado, repassando o clienteId do
 * usuario logado. "?clienteId=" aqui nao e, portanto, uma rota publica --
 * confia em quem a chama do mesmo jeito que StatusResource confia na
 * iniciativa do arcatrak-server.
 */
@Path("financeiro/boletos")
@Produces(MediaType.APPLICATION_JSON)
public class BoletoResource {

    private static final Logger LOGGER = LoggerFactory.getLogger(BoletoResource.class);

    private final BoletoRepository boletoRepository;
    private final CobrancaRepository cobrancaRepository;
    private final ContratoRepository contratoRepository;
    private final ArcatrakServerClient arcatrakServerClient;
    private final OrigemContratoFactory origemContratoFactory;

    @Inject
    public BoletoResource(
            BoletoRepository boletoRepository,
            CobrancaRepository cobrancaRepository,
            ContratoRepository contratoRepository,
            ArcatrakServerClient arcatrakServerClient,
            OrigemContratoFactory origemContratoFactory) {
        this.boletoRepository = boletoRepository;
        this.cobrancaRepository = cobrancaRepository;
        this.contratoRepository = contratoRepository;
        this.arcatrakServerClient = arcatrakServerClient;
        this.origemContratoFactory = origemContratoFactory;
    }

    @GET
    @Path("cobranca/{cobrancaId}")
    public Response getByCobranca(@PathParam("cobrancaId") long cobrancaId) {
        Boleto boleto = boletoRepository.findByCobrancaId(cobrancaId);
        if (boleto == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(boleto).build();
    }

    /**
     * clienteId -> boletos do cliente em todos os veiculos dele (uso do app
     * mobile). veiculoId -> boletos daquele veiculo (uso da gestao interna).
     * Sem nenhum dos dois, retorna a carteira toda. status filtra pelo status
     * efetivo da cobranca (pendente/paga/atrasada/cancelada), ja considerando
     * atraso calculado na hora.
     */
    @GET
    public List<BoletoPainelItem> list(
            @QueryParam("clienteId") String clienteId,
            @QueryParam("veiculoId") String veiculoId,
            @QueryParam("status") String status) {

        List<BoletoPainelItem> resultado;
        if (veiculoId == null && clienteId != null) {
            // Unico caso que pode ser um cliente de origem Gestor -- delega pro
            // adapter certo (ver OrigemContratoFactory). veiculoId/sem filtro
            // (gestao interna, carteira toda) continuam 100% locais.
            resultado = origemContratoFactory.obterAdapter(clienteId).boletosPorCliente(clienteId);
        } else {
            resultado = listarLocal(veiculoId, clienteId);
        }

        if (status != null) {
            resultado = resultado.stream()
                    .filter(item -> status.equals(item.getCobrancaStatus()))
                    .collect(Collectors.toList());
        }
        resultado.sort(Comparator.comparing(BoletoPainelItem::getVencimento).reversed());
        return resultado;
    }

    private List<BoletoPainelItem> listarLocal(String veiculoId, String clienteId) {
        List<Contrato> contratos;
        if (veiculoId != null) {
            contratos = contratoRepository.findByVeiculoId(veiculoId);
        } else if (clienteId != null) {
            contratos = contratoRepository.findByClienteId(clienteId);
        } else {
            contratos = contratoRepository.findAll();
        }

        Map<String, ClienteDto> clientesCache = new HashMap<>();
        Map<String, VeiculoDto> veiculosCache = new HashMap<>();
        List<BoletoPainelItem> resultado = new ArrayList<>();

        for (Contrato contrato : contratos) {
            for (Cobranca cobranca : cobrancaRepository.findByContratoId(contrato.getId())) {
                Boleto boleto = boletoRepository.findByCobrancaId(cobranca.getId());
                if (boleto == null) {
                    continue;
                }
                resultado.add(enriquecer(boleto, cobranca, contrato, clientesCache, veiculosCache));
            }
        }
        return resultado;
    }

    private BoletoPainelItem enriquecer(
            Boleto boleto,
            Cobranca cobranca,
            Contrato contrato,
            Map<String, ClienteDto> clientesCache,
            Map<String, VeiculoDto> veiculosCache) {

        ClienteDto cliente = clientesCache.computeIfAbsent(contrato.getClienteId(), this::buscarCliente);
        VeiculoDto veiculo = veiculosCache.computeIfAbsent(contrato.getVeiculoId(), this::buscarVeiculo);

        return BoletoPainelItem.builder(boleto, cobranca, contrato)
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

    private ClienteDto buscarCliente(String clienteId) {
        try {
            return arcatrakServerClient.findClienteByUid(clienteId);
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar o cliente {} no arcatrak-server", clienteId, e);
            return null;
        }
    }

    private VeiculoDto buscarVeiculo(String veiculoId) {
        try {
            return arcatrakServerClient.findVeiculoByUid(veiculoId);
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar o veiculo {} no arcatrak-server", veiculoId, e);
            return null;
        }
    }
}
