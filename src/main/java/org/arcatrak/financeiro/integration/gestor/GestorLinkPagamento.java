package org.arcatrak.financeiro.integration.gestor;

import java.time.Instant;

/** Resposta de POST /clientes/{documento}/links. */
public class GestorLinkPagamento {
    private String url;
    private Long plotId;
    private Long contractNumber;
    private Integer validityDays;
    private Instant expiresAt;
    private Instant createdAt;

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public Long getPlotId() { return plotId; }
    public void setPlotId(Long plotId) { this.plotId = plotId; }
    public Long getContractNumber() { return contractNumber; }
    public void setContractNumber(Long contractNumber) { this.contractNumber = contractNumber; }
    public Integer getValidityDays() { return validityDays; }
    public void setValidityDays(Integer validityDays) { this.validityDays = validityDays; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
