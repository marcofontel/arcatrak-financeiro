package org.arcatrak.financeiro.origem;

import org.arcatrak.financeiro.api.BoletoPainelItem;
import org.arcatrak.financeiro.api.VeiculoFinanceiroItem;

import java.util.List;

/**
 * Abstrai de ONDE vem o contrato e as parcelas de um cliente: do proprio
 * financeiro (Contrato/Cobranca locais) ou do Gestor (sistema de terceiros,
 * consultado ao vivo). Quem decide qual implementacao usar e o
 * OrigemContratoFactory, a partir de Cliente.origemContrato (arcatrak-server).
 *
 * Nao confundir com PaymentProviderPort: aquele escolhe o motor de pagamento
 * (itau/bradesco/bb/asaas/manual) de UM contrato ja sabido ser local. Este
 * aqui decide se o contrato em si e local ou de um sistema externo.
 */
public interface OrigemContratoAdapter {

    /** Equivalente a GET /financeiro/contratos/cliente/{clienteId}. */
    List<VeiculoFinanceiroItem> porCliente(String clienteId);

    /** Equivalente a GET /financeiro/boletos?clienteId={clienteId}. */
    List<BoletoPainelItem> boletosPorCliente(String clienteId);
}
