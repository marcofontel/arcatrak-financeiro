package org.arcatrak.financeiro.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Cobranca {

    public static final String STATUS_PENDENTE = "pendente";
    public static final String STATUS_PAGA = "paga";
    public static final String STATUS_ATRASADA = "atrasada";
    public static final String STATUS_CANCELADA = "cancelada";

    private long id;
    private long contratoId;
    private String competencia;
    private BigDecimal valor;
    private LocalDate vencimento;
    private String status;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getContratoId() { return contratoId; }
    public void setContratoId(long contratoId) { this.contratoId = contratoId; }

    public String getCompetencia() { return competencia; }
    public void setCompetencia(String competencia) { this.competencia = competencia; }

    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }

    public LocalDate getVencimento() { return vencimento; }
    public void setVencimento(LocalDate vencimento) { this.vencimento = vencimento; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
