package org.arcatrak.financeiro.integration.gestor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Espelha o objeto "Contrato" da API do Gestor -- nao confundir com org.arcatrak.financeiro.model.Contrato (local). */
public class GestorContrato {
    private long number;
    private String numberFormatted;
    private String status;
    private LocalDate dateStart;
    private LocalDate dateEnd;
    private LocalDate firstDueDate;
    private Integer dueDay;
    private int installments;
    private BigDecimal monthlyValue;
    private boolean renewed;
    private Long renewedFrom;
    private Long renewedTo;
    private Instant canceledAt;
    private String cancelReason;
    private GestorEmpresaRef company;
    private List<GestorVeiculo> vehicles;
    private GestorFinanceiroResumo financial;

    public long getNumber() { return number; }
    public void setNumber(long number) { this.number = number; }
    public String getNumberFormatted() { return numberFormatted; }
    public void setNumberFormatted(String numberFormatted) { this.numberFormatted = numberFormatted; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getDateStart() { return dateStart; }
    public void setDateStart(LocalDate dateStart) { this.dateStart = dateStart; }
    public LocalDate getDateEnd() { return dateEnd; }
    public void setDateEnd(LocalDate dateEnd) { this.dateEnd = dateEnd; }
    public LocalDate getFirstDueDate() { return firstDueDate; }
    public void setFirstDueDate(LocalDate firstDueDate) { this.firstDueDate = firstDueDate; }
    public Integer getDueDay() { return dueDay; }
    public void setDueDay(Integer dueDay) { this.dueDay = dueDay; }
    public int getInstallments() { return installments; }
    public void setInstallments(int installments) { this.installments = installments; }
    public BigDecimal getMonthlyValue() { return monthlyValue; }
    public void setMonthlyValue(BigDecimal monthlyValue) { this.monthlyValue = monthlyValue; }
    public boolean isRenewed() { return renewed; }
    public void setRenewed(boolean renewed) { this.renewed = renewed; }
    public Long getRenewedFrom() { return renewedFrom; }
    public void setRenewedFrom(Long renewedFrom) { this.renewedFrom = renewedFrom; }
    public Long getRenewedTo() { return renewedTo; }
    public void setRenewedTo(Long renewedTo) { this.renewedTo = renewedTo; }
    public Instant getCanceledAt() { return canceledAt; }
    public void setCanceledAt(Instant canceledAt) { this.canceledAt = canceledAt; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public GestorEmpresaRef getCompany() { return company; }
    public void setCompany(GestorEmpresaRef company) { this.company = company; }
    public List<GestorVeiculo> getVehicles() { return vehicles; }
    public void setVehicles(List<GestorVeiculo> vehicles) { this.vehicles = vehicles; }
    public GestorFinanceiroResumo getFinancial() { return financial; }
    public void setFinancial(GestorFinanceiroResumo financial) { this.financial = financial; }
}
