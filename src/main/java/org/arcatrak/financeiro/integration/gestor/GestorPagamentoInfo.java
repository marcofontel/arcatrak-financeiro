package org.arcatrak.financeiro.integration.gestor;

public class GestorPagamentoInfo {
    private String ourNumber;
    private String digitableLine;
    private String bankSlipUrl;
    private String invoiceUrl;
    private String pixCopyPaste;

    public String getOurNumber() { return ourNumber; }
    public void setOurNumber(String ourNumber) { this.ourNumber = ourNumber; }
    public String getDigitableLine() { return digitableLine; }
    public void setDigitableLine(String digitableLine) { this.digitableLine = digitableLine; }
    public String getBankSlipUrl() { return bankSlipUrl; }
    public void setBankSlipUrl(String bankSlipUrl) { this.bankSlipUrl = bankSlipUrl; }
    public String getInvoiceUrl() { return invoiceUrl; }
    public void setInvoiceUrl(String invoiceUrl) { this.invoiceUrl = invoiceUrl; }
    public String getPixCopyPaste() { return pixCopyPaste; }
    public void setPixCopyPaste(String pixCopyPaste) { this.pixCopyPaste = pixCopyPaste; }
}
