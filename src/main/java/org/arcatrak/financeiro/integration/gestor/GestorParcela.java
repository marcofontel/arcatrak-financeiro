package org.arcatrak.financeiro.integration.gestor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Espelha o objeto "Parcela" da API do Gestor. status (string) vem exatamente
 * como a API devolve: paga, agrupada, baixada, vencida, em_aberto -- ver
 * documentacao, "Situacao da parcela".
 */
public class GestorParcela {
    private long id;
    private int number;
    private LocalDate dueDate;
    private BigDecimal amount;
    private String status;
    private boolean paid;
    private LocalDate paidAt;
    private BigDecimal paidAmount;
    private Long groupedInto;
    private String description;
    private GestorPagamentoInfo payment;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public int getNumber() { return number; }
    public void setNumber(int number) { this.number = number; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public LocalDate getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDate paidAt) { this.paidAt = paidAt; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public Long getGroupedInto() { return groupedInto; }
    public void setGroupedInto(Long groupedInto) { this.groupedInto = groupedInto; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public GestorPagamentoInfo getPayment() { return payment; }
    public void setPayment(GestorPagamentoInfo payment) { this.payment = payment; }
}
