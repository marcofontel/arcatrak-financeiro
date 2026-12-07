package org.arcatrak.financeiro.payment;

public class BoletoEmitido {

    private final String nossoNumero;
    private final String linhaDigitavel;
    private final String providerId;
    private final String pixPayload;
    private final String pixQrCodeBase64;

    /** Construtor original -- mantido pra nao mexer nos providers legados
     *  (Itau/Bradesco/BB/Manual), que so emitem boleto e nao tem providerId
     *  nem PIX. */
    public BoletoEmitido(String nossoNumero, String linhaDigitavel) {
        this(nossoNumero, linhaDigitavel, null, null, null);
    }

    /** Construtor completo -- usado pelo AsaasPaymentProvider, que emite
     *  boleto+PIX numa unica cobranca (billingType=UNDEFINED) e guarda o
     *  id da cobranca no Asaas (providerId) pra consultas/estorno/cartao
     *  posteriores. */
    public BoletoEmitido(String nossoNumero, String linhaDigitavel,
            String providerId, String pixPayload, String pixQrCodeBase64) {
        this.nossoNumero = nossoNumero;
        this.linhaDigitavel = linhaDigitavel;
        this.providerId = providerId;
        this.pixPayload = pixPayload;
        this.pixQrCodeBase64 = pixQrCodeBase64;
    }

    public String getNossoNumero() { return nossoNumero; }
    public String getLinhaDigitavel() { return linhaDigitavel; }
    public String getProviderId() { return providerId; }
    public String getPixPayload() { return pixPayload; }
    public String getPixQrCodeBase64() { return pixQrCodeBase64; }
}
