package org.arcatrak.financeiro.integration.gestor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.Map;

/**
 * Fila unica de chamadas ao Gestor (limite de 120/minuto por chave, dividido
 * entre o login, o app, a tela web e a checagem em lote). Toda chamada
 * espera a vez aqui antes de sair:
 *
 * - no maximo ~100 chamadas/minuto no total ([INTERVALO_MS]), com folga
 *   pro Gestor nao recusar picos curtos;
 * - sai primeiro a de maior prioridade que estiver esperando (ver
 *   GestorPrioridade);
 * - a BAIXA nunca passa de ~80/minuto ([INTERVALO_BAIXA_MS]), pra sobrar
 *   folga pro app sem fila, e pode ser pausada depois de um 429
 *   ([pausarBaixa]);
 * - quem tem prazo (o login) desiste quando a vez nao chegaria dentro dele
 *   ([aguardar] devolve false).
 *
 * A cada [RESUMO_MS] grava no log quantas chamadas sairam de cada
 * prioridade, a maior espera e quantos 429/prazos esgotados houve.
 */
final class GestorLimitador {

    private static final Logger LOGGER = LoggerFactory.getLogger(GestorLimitador.class);

    static final long INTERVALO_MS = 600;        // ~100/min no total
    static final long INTERVALO_BAIXA_MS = 750;  // ~80/min pra checagem em lote
    private static final long RESUMO_MS = 5 * 60_000;

    private long proximaLivre;
    private long proximaBaixa;
    private final Map<GestorPrioridade, Integer> esperando = new EnumMap<>(GestorPrioridade.class);

    private final Map<GestorPrioridade, Integer> chamadas = new EnumMap<>(GestorPrioridade.class);
    private final Map<GestorPrioridade, Long> maiorEspera = new EnumMap<>(GestorPrioridade.class);
    private int respostas429;
    private int prazosEsgotados;
    private long ultimoResumo = System.currentTimeMillis();

    GestorLimitador() {
        for (GestorPrioridade p : GestorPrioridade.values()) {
            esperando.put(p, 0);
            chamadas.put(p, 0);
            maiorEspera.put(p, 0L);
        }
    }

    /**
     * Espera a vez da chamada. prazo = instante (ms) ate quando vale
     * esperar, ou 0 sem prazo. Devolve false se o prazo acabaria antes da
     * vez chegar -- a chamada nao deve sair.
     */
    synchronized boolean aguardar(GestorPrioridade prioridade, long prazo) throws InterruptedException {
        long inicio = System.currentTimeMillis();
        esperando.merge(prioridade, 1, Integer::sum);
        try {
            while (true) {
                long agora = System.currentTimeMillis();
                if (prazo > 0 && agora >= prazo) {
                    prazosEsgotados++;
                    return false;
                }
                if (temNaFrente(prioridade)) {
                    wait(limitarAoPrazo(INTERVALO_MS, agora, prazo));
                    continue;
                }
                long alvo = prioridade == GestorPrioridade.BAIXA
                        ? Math.max(proximaLivre, proximaBaixa)
                        : proximaLivre;
                if (prazo > 0 && alvo >= prazo) {
                    prazosEsgotados++;
                    return false;
                }
                if (agora >= alvo) {
                    proximaLivre = agora + INTERVALO_MS;
                    if (prioridade == GestorPrioridade.BAIXA) {
                        proximaBaixa = agora + INTERVALO_BAIXA_MS;
                    }
                    chamadas.merge(prioridade, 1, Integer::sum);
                    maiorEspera.merge(prioridade, agora - inicio, Math::max);
                    resumirSePrecisar(agora);
                    return true;
                }
                wait(alvo - agora);
            }
        } finally {
            esperando.merge(prioridade, -1, Integer::sum);
            notifyAll();
        }
    }

    /** Depois de um 429: segura a checagem em lote por [ms] pra o limite do Gestor zerar. */
    synchronized void pausarBaixa(long ms) {
        respostas429++;
        proximaBaixa = Math.max(proximaBaixa, System.currentTimeMillis() + ms);
        notifyAll();
    }

    private boolean temNaFrente(GestorPrioridade prioridade) {
        for (GestorPrioridade p : GestorPrioridade.values()) {
            if (p.ordinal() >= prioridade.ordinal()) {
                return false;
            }
            if (esperando.get(p) > 0) {
                return true;
            }
        }
        return false;
    }

    private static long limitarAoPrazo(long espera, long agora, long prazo) {
        return prazo > 0 ? Math.max(1, Math.min(espera, prazo - agora)) : espera;
    }

    private void resumirSePrecisar(long agora) {
        if (agora - ultimoResumo < RESUMO_MS) {
            return;
        }
        LOGGER.info("Gestor ultimos {} min: login {} (maior espera {} ms), app/tela {} (maior espera {} ms), "
                        + "checagem em lote {}, {} resposta(s) 429, {} prazo(s) do login esgotado(s)",
                (agora - ultimoResumo) / 60_000,
                chamadas.get(GestorPrioridade.URGENTE), maiorEspera.get(GestorPrioridade.URGENTE),
                chamadas.get(GestorPrioridade.ALTA), maiorEspera.get(GestorPrioridade.ALTA),
                chamadas.get(GestorPrioridade.BAIXA), respostas429, prazosEsgotados);
        for (GestorPrioridade p : GestorPrioridade.values()) {
            chamadas.put(p, 0);
            maiorEspera.put(p, 0L);
        }
        respostas429 = 0;
        prazosEsgotados = 0;
        ultimoResumo = agora;
    }
}
