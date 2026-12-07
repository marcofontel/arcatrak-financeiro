package org.arcatrak.financeiro.integration.gestor;

import java.util.List;

/** Resposta de GET /clientes/{documento}/contratos/{numero}/parcelas: o contrato + a lista de parcelas (filtrada por status, se pedido). */
public class GestorContratoComParcelas {
    private GestorContrato contract;
    private List<GestorParcela> plots;

    public GestorContrato getContract() { return contract; }
    public void setContract(GestorContrato contract) { this.contract = contract; }
    public List<GestorParcela> getPlots() { return plots; }
    public void setPlots(List<GestorParcela> plots) { this.plots = plots; }
}
