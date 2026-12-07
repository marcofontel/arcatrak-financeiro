package org.arcatrak.financeiro.payment;

import org.arcatrak.financeiro.model.Cobranca;

public interface PaymentProviderPort {

    BoletoEmitido emitirBoleto(Cobranca cobranca);

    String consultarStatus(String nossoNumero);

    void cancelarBoleto(String nossoNumero);

    /**
     * Indica se esse provider sabe cobrar cartao de credito diretamente
     * (pagarComCartao). So o AsaasPaymentProvider suporta isso hoje --
     * os providers legados (Itau/Bradesco/BB/Manual) nao precisam saber
     * disso nem implementar nada: o default aqui os deixa intactos.
     */
    default boolean suportaPagamentoCartao() {
        return false;
    }

    /**
     * Cobra o cartao informado pra pagar a cobranca (a cobranca ja deve ter
     * sido emitida antes via emitirBoleto -- isso so "completa" o pagamento
     * dela por cartao). Nunca deve persistir nem logar numero completo do
     * cartao nem CVV -- so repassa pro provider numa unica requisicao.
     * Lanca UnsupportedOperationException se suportaPagamentoCartao() for
     * false.
     */
    default ResultadoPagamentoCartao pagarComCartao(Cobranca cobranca, DadosCartaoCredito cartao) {
        throw new UnsupportedOperationException(
                "Esse banco nao suporta pagamento direto por cartao de credito");
    }
}
