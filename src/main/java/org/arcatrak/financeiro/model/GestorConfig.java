package org.arcatrak.financeiro.model;

import java.time.Instant;

/**
 * Credencial unica de acesso a API do Gestor (WebDataSoft) -- diferente de
 * CredencialBancaria (uma linha por banco, usada pelo PaymentProviderPort
 * pra emitir boleto), aqui existe SO UMA linha pro sistema inteiro: o
 * Gestor nao e um banco nem emite boleto por nos, e so uma fonte de
 * consulta externa (cliente/contrato/parcela) pra clientes especificos cujo
 * contrato vive la, nao no nosso banco local.
 */
public class GestorConfig {

    private String empresaSlug;
    private String apiKey;
    private Instant atualizadoEm;

    public String getEmpresaSlug() { return empresaSlug; }
    public void setEmpresaSlug(String empresaSlug) { this.empresaSlug = empresaSlug; }

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public Instant getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(Instant atualizadoEm) { this.atualizadoEm = atualizadoEm; }
}
