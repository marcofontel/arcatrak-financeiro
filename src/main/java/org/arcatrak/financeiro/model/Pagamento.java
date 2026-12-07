package org.arcatrak.financeiro.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Pagamento {

    private long id;
    private long cobrancaId;
    private BigDecimal valorPago;
    private LocalDate dataPagamento;
    private String forma;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getCobrancaId() { return cobrancaId; }
    public void setCobrancaId(long cobrancaId) { this.cobrancaId = cobrancaId; }

    public BigDecimal getValorPago() { return valorPago; }
    public void setValorPago(BigDecimal valorPago) { this.valorPago = valorPago; }

    public LocalDate getDataPagamento() { return dataPagamento; }
    public void setDataPagamento(LocalDate dataPagamento) { this.dataPagamento = dataPagamento; }

    public String getForma() { return forma; }
    public void setForma(String forma) { this.forma = forma; }
}
