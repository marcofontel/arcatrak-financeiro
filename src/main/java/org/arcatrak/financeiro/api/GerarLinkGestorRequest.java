package org.arcatrak.financeiro.api;

/** Corpo do POST financeiro/gestor/clientes/{documento}/links. */
public class GerarLinkGestorRequest {
    private Long plotId;
    private Integer validityDays;
    private boolean semValidade;

    public Long getPlotId() { return plotId; }
    public void setPlotId(Long plotId) { this.plotId = plotId; }
    public Integer getValidityDays() { return validityDays; }
    public void setValidityDays(Integer validityDays) { this.validityDays = validityDays; }
    public boolean isSemValidade() { return semValidade; }
    public void setSemValidade(boolean semValidade) { this.semValidade = semValidade; }
}
