package org.arcatrak.financeiro.payment;

import org.arcatrak.financeiro.model.Cobranca;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Provider da Fase 1: nenhuma chamada a banco ou PSP. O "nosso número" é gerado
 * localmente e a baixa é sempre manual (via PagamentoResource), não por webhook.
 * Serve pra validar contrato -> cobranca -> boleto -> pagamento de ponta a ponta
 * antes de conectar um provedor real na Fase 2 -- troca-se so o binding do
 * PaymentProviderPort em AppModule, o resto do dominio nao muda.
 */
public class ManualPaymentProvider implements PaymentProviderPort {

    private final AtomicLong sequence = new AtomicLong(1);

    @Override
    public BoletoEmitido emitirBoleto(Cobranca cobranca) {
        String nossoNumero = "MANUAL-" + sequence.getAndIncrement();
        String linhaDigitavel = "00000.00000 00000.000000 00000.000000 0 00000000000000";
        return new BoletoEmitido(nossoNumero, linhaDigitavel);
    }

    @Override
    public String consultarStatus(String nossoNumero) {
        return "desconhecido - baixa e sempre manual nesta fase";
    }

    @Override
    public void cancelarBoleto(String nossoNumero) {
        // nada a fazer - nao existe chamada externa nesta fase
    }
}
