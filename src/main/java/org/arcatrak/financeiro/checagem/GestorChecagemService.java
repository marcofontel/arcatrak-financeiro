package org.arcatrak.financeiro.checagem;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.integration.gestor.GestorClient;
import org.arcatrak.financeiro.integration.gestor.GestorContrato;
import org.arcatrak.financeiro.integration.gestor.GestorParcela;
import org.arcatrak.financeiro.model.GestorChecagem;
import org.arcatrak.financeiro.model.GestorChecagemItem;
import org.arcatrak.financeiro.repository.GestorChecagemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Checagem em lote do Gestor rodando no servidor (antes rodava no navegador,
 * no GestorLoteController do arcatrak-web): consulta no Gestor os clientes
 * de origem GESTOR, cruza com os veiculos do arcatrak-server e grava o
 * resultado em gestor_checagem_item, cliente a cliente, pra tela acompanhar
 * o progresso. So checa -- bloquear/desbloquear continua manual pela tela.
 *
 * Uma checagem por vez, 3 clientes em paralelo. O ritmo das chamadas e
 * do GestorClient: a checagem roda em prioridade baixa (no maximo ~80/min,
 * e sempre depois das consultas do app que estiverem esperando).
 */
@Singleton
public class GestorChecagemService {

    public static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    private static final Logger LOGGER = LoggerFactory.getLogger(GestorChecagemService.class);
    private static final int CLIENTES_POR_VEZ = 3;
    private static final Duration GUARDAR_ITENS = Duration.ofDays(90);
    private static final String ORIGEM_GESTOR = "GESTOR";

    /** Ja existe uma checagem rodando -- a tela mostra essa em vez de abrir outra. */
    public static class ChecagemEmAndamentoException extends RuntimeException {
        private final long checagemId;

        public ChecagemEmAndamentoException(long checagemId) {
            super("Já existe uma checagem em andamento");
            this.checagemId = checagemId;
        }

        public long getChecagemId() { return checagemId; }
    }

    private final GestorClient gestorClient;
    private final ArcatrakServerClient arcatrakServerClient;
    private final GestorChecagemRepository repository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gestor-checagem");
        t.setDaemon(true);
        return t;
    });

    private Long emAndamento;
    private volatile boolean cancelado;

    @Inject
    public GestorChecagemService(
            GestorClient gestorClient, ArcatrakServerClient arcatrakServerClient,
            GestorChecagemRepository repository) {
        this.gestorClient = gestorClient;
        this.arcatrakServerClient = arcatrakServerClient;
        this.repository = repository;
    }

    /** '' = todas as empresas; o web usa '0' pro admin geral. */
    public static String normalizarEmpresa(String empresaId) {
        return empresaId == null || empresaId.isBlank() || "0".equals(empresaId.trim()) ? "" : empresaId.trim();
    }

    /**
     * Cria a checagem e comeca em segundo plano. clienteUids vazio/null =
     * todos os clientes GESTOR da empresa.
     */
    public synchronized GestorChecagem iniciar(
            String origem, String empresaId, String usuario, int diasAtraso, Set<String> clienteUids) {
        if (emAndamento != null) {
            throw new ChecagemEmAndamentoException(emAndamento);
        }
        GestorChecagem checagem = new GestorChecagem();
        checagem.setOrigem(origem);
        checagem.setStatus(GestorChecagem.STATUS_RODANDO);
        checagem.setEmpresaId(normalizarEmpresa(empresaId));
        checagem.setUsuario(usuario);
        checagem.setDiasAtraso(diasAtraso);
        checagem.setIniciadaEm(Instant.now());
        long id = repository.criar(checagem);
        emAndamento = id;
        cancelado = false;
        executor.submit(() -> executar(id, checagem.getEmpresaId(), diasAtraso, clienteUids));
        return repository.buscar(id);
    }

    public synchronized boolean cancelar(long id) {
        if (emAndamento == null || emAndamento != id) {
            return false;
        }
        cancelado = true;
        return true;
    }

    public synchronized boolean rodando() {
        return emAndamento != null;
    }

    private synchronized void terminou() {
        emAndamento = null;
    }

    private void executar(long id, String empresaId, int diasAtraso, Set<String> clienteUids) {
        AtomicInteger chamadas = new AtomicInteger();
        AtomicInteger consultados = new AtomicInteger();
        AtomicInteger falhasGravacao = new AtomicInteger();
        try {
            repository.limparItensAntigos(Instant.now().minus(GUARDAR_ITENS));

            List<ClienteDto> todosClientes;
            List<VeiculoDto> todosVeiculos;
            try {
                todosClientes = arcatrakServerClient.listClientes();
                todosVeiculos = arcatrakServerClient.listVeiculos();
            } catch (Exception e) {
                throw new IllegalStateException("Falha ao buscar clientes e veículos no arcatrak-server: "
                        + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()), e);
            }
            List<ClienteDto> clientes = todosClientes.stream()
                    .filter(c -> ORIGEM_GESTOR.equals(c.getOrigemContrato()))
                    .filter(c -> empresaId.isEmpty() || empresaId.equals(c.getEmpresaId()))
                    .filter(c -> clienteUids == null || clienteUids.isEmpty() || clienteUids.contains(c.getUid()))
                    .sorted(Comparator.comparing(c -> c.getNome() == null ? "" : c.getNome().toLowerCase()))
                    .toList();
            Map<String, List<VeiculoDto>> veiculosPorCliente = todosVeiculos.stream()
                    .filter(v -> v.getResponsavelId() != null)
                    .filter(v -> empresaId.isEmpty() || empresaId.equals(v.getEmpresaId()))
                    .collect(Collectors.groupingBy(VeiculoDto::getResponsavelId));
            int total = clientes.size();
            repository.atualizarProgresso(id, total, 0, 0);
            LOGGER.info("Checagem Gestor {}: {} cliente(s), empresa '{}'", id, total, empresaId);

            LocalDate hoje = LocalDate.now(ZONA);
            GestorChecagemRegra.ConsultaGestor consulta = consultaGestor(chamadas);
            ExecutorService pool = Executors.newFixedThreadPool(CLIENTES_POR_VEZ);
            try {
                for (ClienteDto cliente : clientes) {
                    pool.submit(() -> {
                        if (cancelado) {
                            return;
                        }
                        try {
                            List<GestorChecagemItem> itens = GestorChecagemRegra.agruparPorVeiculo(
                                    GestorChecagemRegra.checarCliente(cliente,
                                            veiculosPorCliente.getOrDefault(cliente.getUid(), List.of()),
                                            diasAtraso, hoje, consulta));
                            repository.inserirItens(id, itens);
                        } catch (Exception e) {
                            falhasGravacao.incrementAndGet();
                            LOGGER.warn("Checagem Gestor {}: falha ao gravar o cliente {}", id, cliente.getUid(), e);
                        }
                        repository.atualizarProgresso(id, total, consultados.incrementAndGet(), chamadas.get());
                    });
                }
            } finally {
                pool.shutdown();
                pool.awaitTermination(1, TimeUnit.DAYS);
            }
            repository.atualizarProgresso(id, total, consultados.get(), chamadas.get());
            String mensagem = falhasGravacao.get() == 0
                    ? null
                    : falhasGravacao.get() + " cliente(s) não foram gravados";
            repository.finalizar(id,
                    cancelado ? GestorChecagem.STATUS_CANCELADA : GestorChecagem.STATUS_CONCLUIDA, mensagem);
            LOGGER.info("Checagem Gestor {} terminou: {} de {} cliente(s), {} chamada(s)",
                    id, consultados.get(), total, chamadas.get());
        } catch (Exception e) {
            LOGGER.error("Checagem Gestor {} falhou", id, e);
            try {
                repository.finalizar(id, GestorChecagem.STATUS_ERRO,
                        e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            } catch (Exception e2) {
                LOGGER.error("Checagem Gestor {}: falha ao gravar o erro", id, e2);
            }
        } finally {
            terminou();
        }
    }

    private GestorChecagemRegra.ConsultaGestor consultaGestor(AtomicInteger chamadas) {
        return new GestorChecagemRegra.ConsultaGestor() {
            @Override
            public List<GestorContrato> contratos(String documento) {
                chamadas.incrementAndGet();
                return GestorClient.emBaixaPrioridade(() -> gestorClient.listarContratos(documento));
            }

            @Override
            public List<GestorParcela> parcelasVencidas(String documento, long numeroContrato) {
                chamadas.incrementAndGet();
                return GestorClient.emBaixaPrioridade(() -> gestorClient
                        .listarParcelas(documento, String.valueOf(numeroContrato), List.of("vencida"))
                        .getPlots());
            }
        };
    }
}
