package org.arcatrak.financeiro.model;

import java.time.Instant;

/**
 * Mapeamento 1:1 entre um cliente do arcatrak-server (clienteId = uid) e o
 * customer correspondente no Asaas (asaasCustomerId). Guardado localmente
 * so pra evitar recriar um customer novo no Asaas a cada cobranca -- isso
 * NAO viola a regra de "nunca cachear dado real de cliente/veiculo", porque
 * asaasCustomerId nao e um dado do cliente em si, e so um id de referencia
 * de um sistema externo (Asaas), sem nenhuma informacao pessoal.
 */
public class AsaasCliente {

    private String clienteId;
    private String asaasCustomerId;
    private Instant criadoEm;

    public String getClienteId() { return clienteId; }
    public void setClienteId(String clienteId) { this.clienteId = clienteId; }

    public String getAsaasCustomerId() { return asaasCustomerId; }
    public void setAsaasCustomerId(String asaasCustomerId) { this.asaasCustomerId = asaasCustomerId; }

    public Instant getCriadoEm() { return criadoEm; }
    public void setCriadoEm(Instant criadoEm) { this.criadoEm = criadoEm; }
}
