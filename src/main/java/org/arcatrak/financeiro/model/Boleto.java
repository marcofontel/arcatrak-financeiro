package org.arcatrak.financeiro.model;

public class Boleto {

    private long id;
    private long cobrancaId;
    private String provider;
    private String nossoNumero;
    private String linhaDigitavel;
    private String status;
    private String providerId;
    private String pixPayload;
    private String pixQrCodeBase64;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getCobrancaId() { return cobrancaId; }
    public void setCobrancaId(long cobrancaId) { this.cobrancaId = cobrancaId; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getNossoNumero() { return nossoNumero; }
    public void setNossoNumero(String nossoNumero) { this.nossoNumero = nossoNumero; }

    public String getLinhaDigitavel() { return linhaDigitavel; }
    public void setLinhaDigitavel(String linhaDigitavel) { this.linhaDigitavel = linhaDigitavel; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getProviderId() { return providerId; }
    public void setProviderId(String providerId) { this.providerId = providerId; }

    public String getPixPayload() { return pixPayload; }
    public void setPixPayload(String pixPayload) { this.pixPayload = pixPayload; }

    public String getPixQrCodeBase64() { return pixQrCodeBase64; }
    public void setPixQrCodeBase64(String pixQrCodeBase64) { this.pixQrCodeBase64 = pixQrCodeBase64; }
}
