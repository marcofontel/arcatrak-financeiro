package org.arcatrak.financeiro.api;

import org.arcatrak.financeiro.model.Cobranca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Uma cobranca (boleto) enxergada pelo app: valor, vencimento, status e dias de atraso ja calculados. */
public class CobrancaItem {

    public long id;
    public String competencia;
    public BigDecimal valor;
    public LocalDate vencimento;
    public String status;
    public long diasAtraso;

    public static CobrancaItem from(Cobranca cobranca) {
        CobrancaItem item = new CobrancaItem();
        item.id = cobranca.getId();
        item.competencia = cobranca.getCompetencia();
        item.valor = cobranca.getValor();
        item.vencimento = cobranca.getVencimento();
        item.status = cobranca.getStatus();
        item.diasAtraso = (Cobranca.STATUS_PENDENTE.equals(cobranca.getStatus())
                && cobranca.getVencimento().isBefore(LocalDate.now()))
                ? ChronoUnit.DAYS.between(cobranca.getVencimento(), LocalDate.now())
                : 0;
        return item;
    }
}
