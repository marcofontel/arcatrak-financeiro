package org.arcatrak.financeiro.origem;

import org.arcatrak.financeiro.api.BoletoPainelItem;
import org.arcatrak.financeiro.api.CobrancaItem;
import org.arcatrak.financeiro.api.InadimplenciaVeiculoItem;
import org.arcatrak.financeiro.api.VeiculoFinanceiroItem;
import org.arcatrak.financeiro.checagem.GestorChecagemRegra;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.integration.gestor.GestorClient;
import org.arcatrak.financeiro.integration.gestor.GestorContrato;
import org.arcatrak.financeiro.integration.gestor.GestorContratoComParcelas;
import org.arcatrak.financeiro.integration.gestor.GestorPagamentoInfo;
import org.arcatrak.financeiro.integration.gestor.GestorParcela;
import org.arcatrak.financeiro.integration.gestor.GestorVeiculo;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Contrato e parcelas vem inteiramente do Gestor (sistema de terceiros),
 * buscados ao vivo via GestorClient -- nunca persistidos localmente. Nao ha
 * Contrato/Cobranca locais pra um cliente nesta origem (ver
 * Cliente.origemContrato no arcatrak-server).
 *
 * Diferenca estrutural importante: um contrato local e sempre 1 cliente + 1
 * veiculo; um contrato do Gestor pode cobrir varios veiculos
 * (GestorContrato.vehicles). Pra encaixar no formato VeiculoFinanceiroItem/
 * BoletoPainelItem (pensados como "por veiculo"), este adapter emite um item
 * por veiculo do contrato, todos compartilhando o mesmo contratoId e as
 * mesmas parcelas -- mesma ideia de "visao por veiculo" que a tela Consulta
 * Gestor do arcatrak-web ja usa.
 *
 * Cruzamento de veiculo: o Gestor so devolve placa/chassi (texto), nao um id
 * do arcatrak-server. O cruzamento por placa/chassi (normalizando -- so
 * letras e numeros, maiusculo) e a mesma logica ja usada em
 * gestor_consulta_page.dart (_veiculoLocalCorrespondente), agora tambem
 * aqui no backend. Sem correspondencia, o item ainda e emitido (nunca
 * descartado), so sem veiculoId/apelido/status de bloqueio.
 */
public class GestorOrigemContratoAdapter implements OrigemContratoAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GestorOrigemContratoAdapter.class);
    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    private static final Pattern NAO_ALFANUMERICO = Pattern.compile("[^A-Za-z0-9]");
    private static final DateTimeFormatter COMPETENCIA_FORMAT = DateTimeFormatter.ofPattern("MM/yyyy");

    private final GestorClient gestorClient;
    private final ArcatrakServerClient arcatrakServerClient;

    public GestorOrigemContratoAdapter(GestorClient gestorClient, ArcatrakServerClient arcatrakServerClient) {
        this.gestorClient = gestorClient;
        this.arcatrakServerClient = arcatrakServerClient;
    }

    @Override
    public List<VeiculoFinanceiroItem> porCliente(String clienteId) {
        String documento = buscarDocumento(clienteId);
        if (documento == null) {
            return List.of();
        }
        List<VeiculoDto> veiculosLocais = listarVeiculosLocais(clienteId);

        List<VeiculoFinanceiroItem> resultado = new ArrayList<>();
        LocalDate hoje = LocalDate.now(ZONA);
        for (GestorContrato contrato : listarContratos(documento)) {
            List<GestorVeiculo> veiculos = veiculosListaveis(contrato, veiculosLocais, hoje);
            if (veiculos.isEmpty()) {
                continue;
            }
            List<GestorParcela> parcelas = listarParcelasValidas(documento, contrato);
            List<CobrancaItem> cobrancaItems = parcelas.stream()
                    .map(this::paraCobrancaItem)
                    .sorted(Comparator.comparing((CobrancaItem c) -> c.vencimento).reversed())
                    .collect(Collectors.toList());
            BigDecimal totalEmAtraso = cobrancaItems.stream()
                    .filter(c -> c.diasAtraso > 0)
                    .map(c -> c.valor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            CobrancaItem proximoVencimento = cobrancaItems.stream()
                    .filter(c -> Cobranca.STATUS_PENDENTE.equals(c.status))
                    .min(Comparator.comparing(c -> c.vencimento))
                    .orElse(null);
            String contratoStatus = mapearStatusContrato(contrato, totalEmAtraso);

            for (GestorVeiculo veiculoGestor : veiculos) {
                VeiculoDto match = encontrarVeiculoLocal(veiculoGestor, veiculosLocais);

                VeiculoFinanceiroItem item = new VeiculoFinanceiroItem();
                item.contratoId = contrato.getNumber();
                item.veiculoId = match != null ? match.getUid() : "";
                item.veiculoPlaca = match != null ? match.getPlaca() : veiculoGestor.getLicensePlate();
                item.veiculoApelido = match != null ? match.getApelido() : null;
                item.veiculoAtivo = match != null ? match.getAtivo() : null;
                item.veiculoBloqueadoPorInadimplencia = match != null && match.getBloqueadoPorInadimplencia();
                item.valorMensalidade = contrato.getMonthlyValue();
                item.diaVencimento = contrato.getDueDay() != null ? contrato.getDueDay() : 0;
                item.banco = "gestor";
                item.contratoStatus = contratoStatus;
                item.cobrancas = cobrancaItems;
                item.proximoVencimento = proximoVencimento;
                item.totalEmAtraso = totalEmAtraso;
                resultado.add(item);
            }
        }
        return resultado;
    }

    @Override
    public List<BoletoPainelItem> boletosPorCliente(String clienteId) {
        String documento = buscarDocumento(clienteId);
        if (documento == null) {
            return List.of();
        }
        List<VeiculoDto> veiculosLocais = listarVeiculosLocais(clienteId);

        List<BoletoPainelItem> resultado = new ArrayList<>();
        LocalDate hoje = LocalDate.now(ZONA);
        for (GestorContrato contrato : listarContratos(documento)) {
            List<GestorVeiculo> veiculos = veiculosListaveis(contrato, veiculosLocais, hoje);
            if (veiculos.isEmpty()) {
                continue;
            }
            List<GestorParcela> parcelas = listarParcelasValidas(documento, contrato);
            for (GestorVeiculo veiculoGestor : veiculos) {
                VeiculoDto match = encontrarVeiculoLocal(veiculoGestor, veiculosLocais);
                String veiculoId = match != null ? match.getUid() : "";

                for (GestorParcela parcela : parcelas) {
                    String status = mapearStatusParcela(parcela);
                    long diasAtraso = diasAtraso(parcela, status);
                    GestorPagamentoInfo pagamento = parcela.getPayment();
                    resultado.add(BoletoPainelItem.builderGestor(
                            contrato.getNumber(), clienteId, veiculoId,
                            parcela.getId(),
                            parcela.getDueDate() != null ? parcela.getDueDate().format(COMPETENCIA_FORMAT) : null,
                            parcela.getAmount(), parcela.getDueDate(),
                            status, diasAtraso,
                            pagamento != null ? pagamento.getOurNumber() : null,
                            pagamento != null ? pagamento.getDigitableLine() : null,
                            pagamento != null ? pagamento.getPixCopyPaste() : null
                    ).build());
                }
            }
        }
        return resultado;
    }

    /**
     * Maior atraso por veiculo do cliente, pro desbloqueio no login (ver
     * InadimplenciaResource). Diferente de porCliente/boletosPorCliente, aqui
     * NENHUMA falha e engolida: se o arcatrak-server ou o Gestor nao
     * responderem, lanca excecao -- uma lista vazia seria lida como "nada em
     * atraso" e desbloquearia o veiculo sem o cliente ter pago.
     *
     * Veiculo local sem contrato correspondente no Gestor (placa/chassi nao
     * bate) simplesmente nao aparece no resultado.
     */
    public List<InadimplenciaVeiculoItem> situacaoInadimplencia(String clienteId) throws Exception {
        ClienteDto cliente = arcatrakServerClient.findClienteByUid(clienteId);
        if (cliente == null) {
            throw new IllegalArgumentException("Cliente " + clienteId + " nao encontrado no arcatrak-server");
        }
        String documento = cliente.getCnpj() != null && !cliente.getCnpj().isBlank()
                ? cliente.getCnpj() : cliente.getCpf();
        if (documento == null || documento.isBlank()) {
            throw new IllegalArgumentException("Cliente " + clienteId + " nao tem cpf/cnpj cadastrado");
        }
        List<VeiculoDto> veiculosLocais = arcatrakServerClient.listVeiculosDoCliente(clienteId);

        Map<String, InadimplenciaVeiculoItem> porVeiculo = new LinkedHashMap<>();
        for (GestorContrato contrato : gestorClient.listarContratos(documento)) {
            List<GestorVeiculo> veiculos = contrato.getVehicles();
            if (veiculos == null || veiculos.isEmpty()) {
                continue;
            }
            List<GestorParcela> plots = gestorClient
                    .listarParcelas(documento, String.valueOf(contrato.getNumber()), null)
                    .getPlots();
            long maiorAtraso = 0;
            int vencidas = 0;
            if (plots != null) {
                for (GestorParcela parcela : plots) {
                    if ("agrupada".equals(parcela.getStatus())) {
                        continue;
                    }
                    String status = mapearStatusParcela(parcela);
                    if (Cobranca.STATUS_ATRASADA.equals(status)) {
                        vencidas++;
                        maiorAtraso = Math.max(maiorAtraso, diasAtraso(parcela, status));
                    }
                }
            }
            for (GestorVeiculo veiculoGestor : veiculos) {
                VeiculoDto match = encontrarVeiculoLocal(veiculoGestor, veiculosLocais);
                if (match == null) {
                    continue;
                }
                // Mesmo veiculo em mais de um contrato: vale o pior atraso.
                InadimplenciaVeiculoItem item = porVeiculo.computeIfAbsent(match.getUid(), uid -> {
                    InadimplenciaVeiculoItem novo = new InadimplenciaVeiculoItem();
                    novo.veiculoId = uid;
                    novo.placa = match.getPlaca();
                    return novo;
                });
                item.maiorAtrasoDias = Math.max(item.maiorAtrasoDias, maiorAtraso);
                item.parcelasVencidas += vencidas;
            }
        }
        return new ArrayList<>(porVeiculo.values());
    }

    /**
     * Veiculos do contrato que o app pode ver: todos, se o contrato esta
     * vigente; fora da vigencia (ou cancelado), so os que sao do cliente
     * aqui (placa/chassi). Lista vazia = o contrato nao aparece.
     */
    private List<GestorVeiculo> veiculosListaveis(
            GestorContrato contrato, List<VeiculoDto> veiculosLocais, LocalDate hoje) {
        List<GestorVeiculo> veiculos = contrato.getVehicles();
        if (veiculos == null || veiculos.isEmpty()) {
            return List.of();
        }
        if (GestorChecagemRegra.vigente(contrato, hoje)) {
            return veiculos;
        }
        return veiculos.stream()
                .filter(v -> encontrarVeiculoLocal(v, veiculosLocais) != null)
                .toList();
    }

    private String buscarDocumento(String clienteId) {
        ClienteDto cliente;
        try {
            cliente = arcatrakServerClient.findClienteByUid(clienteId);
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar o cliente {} no arcatrak-server", clienteId, e);
            return null;
        }
        if (cliente == null) {
            LOGGER.warn("Cliente {} nao encontrado no arcatrak-server", clienteId);
            return null;
        }
        String documento = cliente.getCnpj() != null && !cliente.getCnpj().isBlank()
                ? cliente.getCnpj() : cliente.getCpf();
        if (documento == null || documento.isBlank()) {
            LOGGER.warn("Cliente {} nao tem cpf/cnpj cadastrado -- nao da pra consultar o Gestor", clienteId);
            return null;
        }
        return documento;
    }

    private List<VeiculoDto> listarVeiculosLocais(String clienteId) {
        try {
            return arcatrakServerClient.listVeiculosDoCliente(clienteId);
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel listar os veiculos do cliente {} no arcatrak-server", clienteId, e);
            return List.of();
        }
    }

    private List<GestorContrato> listarContratos(String documento) {
        try {
            return gestorClient.listarContratos(documento);
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar contratos no Gestor pro documento {}", documento, e);
            return List.of();
        }
    }

    private List<GestorParcela> listarParcelasValidas(String documento, GestorContrato contrato) {
        try {
            GestorContratoComParcelas resposta =
                    gestorClient.listarParcelas(documento, String.valueOf(contrato.getNumber()), null);
            List<GestorParcela> plots = resposta.getPlots();
            if (plots == null) {
                return List.of();
            }
            // "agrupada": parcela foi absorvida por outra (groupedInto) -- mostrar as duas
            // contaria o mesmo valor duas vezes.
            return plots.stream()
                    .filter(p -> !"agrupada".equals(p.getStatus()))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar parcelas do contrato {} no Gestor", contrato.getNumber(), e);
            return List.of();
        }
    }

    private CobrancaItem paraCobrancaItem(GestorParcela parcela) {
        CobrancaItem item = new CobrancaItem();
        item.id = parcela.getId();
        item.competencia = parcela.getDueDate() != null ? parcela.getDueDate().format(COMPETENCIA_FORMAT) : null;
        item.valor = parcela.getAmount();
        item.vencimento = parcela.getDueDate();
        item.status = mapearStatusParcela(parcela);
        item.diasAtraso = diasAtraso(parcela, item.status);
        return item;
    }

    /** vem como string livre da API do Gestor: paga, baixada, vencida, em_aberto (agrupada ja foi filtrada antes). */
    private String mapearStatusParcela(GestorParcela parcela) {
        String status = parcela.getStatus();
        if ("paga".equals(status) || "baixada".equals(status) || parcela.isPaid()) {
            return Cobranca.STATUS_PAGA;
        }
        if ("vencida".equals(status)) {
            return Cobranca.STATUS_ATRASADA;
        }
        if ("em_aberto".equals(status)) {
            return Cobranca.STATUS_PENDENTE;
        }
        LOGGER.warn("Status de parcela desconhecido vindo do Gestor: '{}' (parcela {})", status, parcela.getId());
        return Cobranca.STATUS_PENDENTE;
    }

    private long diasAtraso(GestorParcela parcela, String statusMapeado) {
        if (!Cobranca.STATUS_ATRASADA.equals(statusMapeado) || parcela.getDueDate() == null) {
            return 0;
        }
        return Math.max(0, ChronoUnit.DAYS.between(parcela.getDueDate(), LocalDate.now()));
    }

    private String mapearStatusContrato(GestorContrato contrato, BigDecimal totalEmAtraso) {
        if (contrato.getCanceledAt() != null) {
            return Contrato.STATUS_CANCELADO;
        }
        return totalEmAtraso.compareTo(BigDecimal.ZERO) > 0
                ? Contrato.STATUS_INADIMPLENTE
                : Contrato.STATUS_ATIVO;
    }

    private VeiculoDto encontrarVeiculoLocal(GestorVeiculo veiculoGestor, List<VeiculoDto> veiculosLocais) {
        String placaGestor = normalizar(veiculoGestor.getLicensePlate());
        String chassiGestor = normalizar(veiculoGestor.getChassis());
        for (VeiculoDto local : veiculosLocais) {
            if (!placaGestor.isEmpty() && placaGestor.equals(normalizar(local.getPlaca()))) {
                return local;
            }
            if (!chassiGestor.isEmpty() && chassiGestor.equals(normalizar(local.getChassi()))) {
                return local;
            }
        }
        return null;
    }

    private String normalizar(String valor) {
        return valor == null ? "" : NAO_ALFANUMERICO.matcher(valor).replaceAll("").toUpperCase();
    }
}
