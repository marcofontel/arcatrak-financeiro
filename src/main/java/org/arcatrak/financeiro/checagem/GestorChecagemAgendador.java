package org.arcatrak.financeiro.checagem;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import org.arcatrak.financeiro.model.GestorChecagem;
import org.arcatrak.financeiro.model.GestorChecagemAgenda;
import org.arcatrak.financeiro.repository.GestorChecagemAgendaRepository;
import org.arcatrak.financeiro.repository.GestorChecagemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Dispara a checagem automatica do Gestor no horario configurado de cada
 * empresa (gestor_checagem_agenda), uma vez por dia, no horario de
 * Brasilia. Confere a cada minuto; se o servico estava fora do ar no
 * horario (ou outra checagem estava rodando), ainda dispara dentro de
 * [JANELA] depois do horario -- mais tarde que isso fica pro dia seguinte,
 * pra quem salvar a agenda durante o dia nao disparar uma checagem na hora.
 */
@Singleton
public class GestorChecagemAgendador {

    private static final Logger LOGGER = LoggerFactory.getLogger(GestorChecagemAgendador.class);
    static final Duration JANELA = Duration.ofHours(6);

    private final GestorChecagemAgendaRepository agendaRepository;
    private final GestorChecagemRepository checagemRepository;
    private final GestorChecagemService service;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "gestor-checagem-agenda");
        t.setDaemon(true);
        return t;
    });

    @Inject
    public GestorChecagemAgendador(
            GestorChecagemAgendaRepository agendaRepository,
            GestorChecagemRepository checagemRepository,
            GestorChecagemService service) {
        this.agendaRepository = agendaRepository;
        this.checagemRepository = checagemRepository;
        this.service = service;
    }

    public void iniciar() {
        int interrompidas = checagemRepository.marcarInterrompidas();
        if (interrompidas > 0) {
            LOGGER.warn("{} checagem(ns) do Gestor marcada(s) como interrompida(s) no boot", interrompidas);
        }
        scheduler.scheduleAtFixedRate(this::conferir, 1, 1, TimeUnit.MINUTES);
    }

    private void conferir() {
        try {
            ZonedDateTime agora = ZonedDateTime.now(GestorChecagemService.ZONA);
            for (GestorChecagemAgenda agenda : agendaRepository.listarAtivas()) {
                if (!deveRodar(agenda, agora.toLocalDate(), agora.toLocalTime()) || service.rodando()) {
                    continue;
                }
                try {
                    service.iniciar(GestorChecagem.ORIGEM_AUTOMATICA, agenda.getEmpresaId(),
                            "Automática", agenda.getDiasAtraso(), null);
                    agendaRepository.marcarExecucao(agenda.getEmpresaId(), agora.toLocalDate());
                    LOGGER.info("Checagem automatica do Gestor disparada (empresa '{}')", agenda.getEmpresaId());
                } catch (GestorChecagemService.ChecagemEmAndamentoException e) {
                    // outra comecou entre o rodando() e o iniciar -- tenta no proximo minuto
                }
            }
        } catch (Exception e) {
            // Sem o catch, uma excecao cancelaria o scheduleAtFixedRate pra sempre.
            LOGGER.error("Falha ao conferir a agenda da checagem do Gestor", e);
        }
    }

    static boolean deveRodar(GestorChecagemAgenda agenda, LocalDate hoje, LocalTime agora) {
        if (!agenda.isAtivo() || hoje.equals(agenda.getUltimaExecucao())) {
            return false;
        }
        LocalTime horario = LocalTime.parse(agenda.getHorario());
        LocalTime fimJanela = horario.plus(JANELA);
        // A janela nao passa da meia-noite (senao a checagem das 23:00
        // rodaria de novo a 01:00, que ja e "outro dia").
        boolean passaMeiaNoite = fimJanela.isBefore(horario);
        return !agora.isBefore(horario) && (passaMeiaNoite || agora.isBefore(fimJanela));
    }
}
