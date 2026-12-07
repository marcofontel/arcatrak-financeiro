package org.arcatrak.financeiro.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Agenda da checagem automatica do Gestor de uma empresa (empresaId vazio =
 * todas as empresas, usado pelo admin geral). horario e "HH:mm" no horario
 * de Brasilia (ver GestorChecagemAgendador).
 */
public class GestorChecagemAgenda {

    private String empresaId;
    private boolean ativo;
    private String horario;
    private int diasAtraso;
    private LocalDate ultimaExecucao;
    private String atualizadoPor;
    private Instant atualizadoEm;

    public String getEmpresaId() { return empresaId; }
    public void setEmpresaId(String empresaId) { this.empresaId = empresaId; }

    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    public String getHorario() { return horario; }
    public void setHorario(String horario) { this.horario = horario; }

    public int getDiasAtraso() { return diasAtraso; }
    public void setDiasAtraso(int diasAtraso) { this.diasAtraso = diasAtraso; }

    public LocalDate getUltimaExecucao() { return ultimaExecucao; }
    public void setUltimaExecucao(LocalDate ultimaExecucao) { this.ultimaExecucao = ultimaExecucao; }

    public String getAtualizadoPor() { return atualizadoPor; }
    public void setAtualizadoPor(String atualizadoPor) { this.atualizadoPor = atualizadoPor; }

    public Instant getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(Instant atualizadoEm) { this.atualizadoEm = atualizadoEm; }
}
