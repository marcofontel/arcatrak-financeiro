package org.arcatrak.financeiro.payment;

import com.google.inject.Inject;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.model.CredencialBancaria;
import org.arcatrak.financeiro.payment.asaas.AsaasPaymentProvider;
import org.arcatrak.financeiro.payment.bb.BancoDoBrasilPaymentProvider;
import org.arcatrak.financeiro.payment.bradesco.BradescoPaymentProvider;
import org.arcatrak.financeiro.payment.itau.ItauPaymentProvider;
import org.arcatrak.financeiro.repository.AsaasClienteRepository;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;
import org.arcatrak.financeiro.repository.CredencialBancariaRepository;

/**
 * Constroi o PaymentProviderPort correto pro banco escolhido em CADA
 * contrato (Contrato.banco) -- ver CobrancaResource, que busca o contrato
 * da cobranca e passa o banco dele aqui. "manual" (ou banco nulo) sempre
 * cai no ManualPaymentProvider, sem precisar de credencial cadastrada.
 * Qualquer outro banco precisa estar cadastrado E marcado como ativo em
 * credencial_bancaria (ver CredencialBancariaResource, que e o jeito de
 * ligar/desligar isso pelo frontend sem reiniciar o servico) -- senao
 * lanca IllegalStateException.
 */
public class PaymentProviderFactory {

    private final CredencialBancariaRepository credencialBancariaRepository;
    private final ContratoRepository contratoRepository;
    private final BoletoRepository boletoRepository;
    private final ArcatrakServerClient arcatrakServerClient;
    private final AsaasClienteRepository asaasClienteRepository;

    @Inject
    public PaymentProviderFactory(
            CredencialBancariaRepository credencialBancariaRepository,
            ContratoRepository contratoRepository,
            BoletoRepository boletoRepository,
            ArcatrakServerClient arcatrakServerClient,
            AsaasClienteRepository asaasClienteRepository) {
        this.credencialBancariaRepository = credencialBancariaRepository;
        this.contratoRepository = contratoRepository;
        this.boletoRepository = boletoRepository;
        this.arcatrakServerClient = arcatrakServerClient;
        this.asaasClienteRepository = asaasClienteRepository;
    }

    public PaymentProviderPort getProvider(String banco) {
        if (banco == null || CredencialBancaria.BANCO_MANUAL.equals(banco)) {
            return new ManualPaymentProvider();
        }
        CredencialBancaria credencial = credencialBancariaRepository.findByBanco(banco);
        if (credencial == null || !credencial.isAtivo()) {
            throw new IllegalStateException(
                    "Banco '" + banco + "' nao esta ativo ou configurado -- ative-o na tela de credenciais bancarias");
        }
        return construir(credencial);
    }

    private PaymentProviderPort construir(CredencialBancaria c) {
        switch (c.getBanco()) {
            case CredencialBancaria.BANCO_ITAU:
                return new ItauPaymentProvider(
                        c.getBaseUrl(), c.getTokenUrl(), c.getClientId(), c.getClientSecret(),
                        c.getCertPath(), c.getCertPassword(), c.getCarteira());
            case CredencialBancaria.BANCO_BRADESCO:
                return new BradescoPaymentProvider(
                        c.getClientId(), c.getClientSecret(), c.getCertPath(), c.getCertPassword(),
                        c.getBaseUrl(), c.getConvenio());
            case CredencialBancaria.BANCO_BB:
                return new BancoDoBrasilPaymentProvider(
                        c.getBaseUrl(), c.getTokenUrl(), c.getClientId(), c.getClientSecret(), c.getAppKey(),
                        c.getConvenio(), c.getCarteira(), c.getVariacaoCarteira());
            case CredencialBancaria.BANCO_ASAAS:
                return new AsaasPaymentProvider(
                        c.getBaseUrl(), c.getClientSecret(),
                        contratoRepository, boletoRepository, arcatrakServerClient, asaasClienteRepository);
            case CredencialBancaria.BANCO_MANUAL:
            default:
                return new ManualPaymentProvider();
        }
    }
}
