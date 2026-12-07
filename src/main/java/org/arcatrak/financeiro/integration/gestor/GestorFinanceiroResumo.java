package org.arcatrak.financeiro.integration.gestor;

import java.math.BigDecimal;

public class GestorFinanceiroResumo {
    private int installmentsTotal;
    private int paid;
    private int open;
    private BigDecimal openAmount;
    private int overdue;
    private BigDecimal overdueAmount;

    public int getInstallmentsTotal() { return installmentsTotal; }
    public void setInstallmentsTotal(int installmentsTotal) { this.installmentsTotal = installmentsTotal; }
    public int getPaid() { return paid; }
    public void setPaid(int paid) { this.paid = paid; }
    public int getOpen() { return open; }
    public void setOpen(int open) { this.open = open; }
    public BigDecimal getOpenAmount() { return openAmount; }
    public void setOpenAmount(BigDecimal openAmount) { this.openAmount = openAmount; }
    public int getOverdue() { return overdue; }
    public void setOverdue(int overdue) { this.overdue = overdue; }
    public BigDecimal getOverdueAmount() { return overdueAmount; }
    public void setOverdueAmount(BigDecimal overdueAmount) { this.overdueAmount = overdueAmount; }
}
