package org.arcatrak.financeiro.origem;

import org.arcatrak.financeiro.api.BoletoPainelItem;
import org.arcatrak.financeiro.api.VeiculoFinanceiroItem;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.model.Boleto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Comportamento de hoje, inalterado: contrato/cobranca sao lidos das tabelas
 * locais (Contrato/Cobranca), so enriquecidos ao vivo com dados de cliente/
 * veiculo do arcatrak-server. Mesma logica que ja estava em ContratoResource
 * e BoletoResource antes do OrigemContratoFactory existir.
 */
public class LocalOrigemContratoAdapter implements OrigemContratoAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocalOrigemContratoAdapter.class);

    private final ContratoRepository contratoRepository;
    private final CobrancaRepository cobrancaRepository;
    private final BoletoRepository boletoRepository;
    private final ArcatrakServerClient arcatrakServerClient;

    public LocalOrigemContratoAdapter(
            ContratoRepository contratoRepository,
            CobrancaRepository cobrancaRepository,
            BoletoRepository boletoRepository,
            ArcatrakServerClient arcatrakServerClient) {
        this.contratoRepository = contratoRepository;
        this.cobrancaRepository = cobrancaRepository;
        this.boletoRepository = boletoRepository;
        this.arcatrakServerClient = arcatrakServerClient;
    }

    @Override
    public List<VeiculoFinanceiroItem> porCliente(String clienteId) {
        return contratoRepository.findByClienteId(clienteId).stream()
                .map(this::enriquecerFinanceiro)
                .collect(Collectors.toList());
    }

    private VeiculoFinanceiroItem enriquecerFinanceiro(Contrato contrato) {
        VeiculoDto veiculo = buscarVeiculo(contrato.getVeiculoId());
        List<Cobranca> cobrancas = cobrancaRepository.findByContratoId(contrato.getId());
        return VeiculoFinanceiroItem.build(contrato, veiculo, cobrancas);
    }

    @Override
    public List<BoletoPainelItem> boletosPorCliente(String clienteId) {
        List<Contrato> contratos = contratoRepository.findByClienteId(clienteId);

        Map<String, ClienteDto> clientesCache = new HashMap<>();
        Map<String, VeiculoDto> veiculosCache = new HashMap<>();
        List<BoletoPainelItem> resultado = new ArrayList<>();

        for (Contrato contrato : contratos) {
            for (Cobranca cobranca : cobrancaRepository.findByContratoId(contrato.getId())) {
                Boleto boleto = boletoRepository.findByCobrancaId(cobranca.getId());
                if (boleto == null) {
                    continue;
                }
                ClienteDto cliente = clientesCache.computeIfAbsent(contrato.getClienteId(), this::buscarCliente);
                VeiculoDto veiculo = veiculosCache.computeIfAbsent(contrato.getVeiculoId(), this::buscarVeiculo);
                resultado.add(BoletoPainelItem.builder(boleto, cobranca, contrato)
                        .cliente(
                                cliente != null ? cliente.getNome() : "(nao encontrado no arcatrak-server)",
                                cliente != null ? (cliente.getCnpj() != null ? cliente.getCnpj() : cliente.getCpf()) : null)
                        .veiculo(
                                veiculo != null ? veiculo.getPlaca() : "(nao encontrado no arcatrak-server)",
                                veiculo != null ? veiculo.getApelido() : null,
                                veiculo != null ? veiculo.getAtivo() : null,
                                veiculo != null && veiculo.getBloqueadoPorInadimplencia())
                        .build());
            }
        }
        return resultado;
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
