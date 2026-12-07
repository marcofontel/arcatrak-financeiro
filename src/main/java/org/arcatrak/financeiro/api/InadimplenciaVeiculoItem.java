package org.arcatrak.financeiro.api;

/**
 * Situacao de atraso de UM veiculo do arcatrak-server, montada a partir das
 * parcelas do Gestor (ver GestorOrigemContratoAdapter.situacaoInadimplencia).
 * E o que o arcatrak-server consulta no login do cliente pra decidir se
 * desbloqueia um veiculo bloqueado por inadimplencia -- a regra (dias de
 * tolerancia) fica do lado de la, aqui so vai o fato.
 */
public class InadimplenciaVeiculoItem {

    public String veiculoId;
    public String placa;
    /** Dias da parcela vencida (nao paga, nao agrupada) mais antiga; 0 = nada vencido. */
    public long maiorAtrasoDias;
    public int parcelasVencidas;
}
