package org.arcatrak.financeiro.api;

import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Situacao financeira de UM veiculo de um cliente: contrato, todas as
 * cobrancas (pagas/pendentes/atrasadas) e a proxima a vencer -- pra
 * telas tipo "lista de veiculos do cliente" no app mostrarem de cara o
 * que esta pago, o que esta atrasado e o proximo boleto.
 */
public class VeiculoFinanceiroItem {

    public long contratoId;
    public String veiculoId;
    public String veiculoPlaca;
    public String veiculoApelido;
    public Boolean veiculoAtivo;
    public boolean veiculoBloqueadoPorInadimplencia;
    public BigDecimal valorMensalidade;
    public int diaVencimento;
    public String banco;
    public String contratoStatus;
    public List<CobrancaItem> cobrancas;
    public CobrancaItem proximoVencimento;
    public BigDecimal totalEmAtraso;

    public static VeiculoFinanceiroItem build(Contrato contrato, VeiculoDto veiculo, List<Cobranca> cobrancasRaw) {
        VeiculoFinanceiroItem item = new VeiculoFinanceiroItem();
        item.contratoId = contrato.getId();
        item.veiculoId = contrato.getVeiculoId();
        item.veiculoPlaca = veiculo != null ? veiculo.getPlaca() : "(nao encontrado no arcatrak-server)";
        item.veiculoApelido = veiculo != null ? veiculo.getApelido() : null;
        item.veiculoAtivo = veiculo != null ? veiculo.getAtivo() : null;
        item.veiculoBloqueadoPorInadimplencia = veiculo != null && veiculo.getBloqueadoPorInadimplencia();
        item.valorMensalidade = contrato.getValor();
        item.diaVencimento = contrato.getDiaVencimento();
        item.banco = contrato.getBanco();

        item.cobrancas = cobrancasRaw.stream()
                .map(CobrancaItem::from)
                .sorted(Comparator.comparing((CobrancaItem c) -> c.vencimento).reversed())
                .collect(Collectors.toList());

        item.proximoVencimento = item.cobrancas.stream()
                .filter(c -> Cobranca.STATUS_PENDENTE.equals(c.status))
                .min(Comparator.comparing(c -> c.vencimento))
                .orElse(null);

        item.totalEmAtraso = item.cobrancas.stream()
                .filter(c -> c.diasAtraso > 0)
                .map(c -> c.valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (Contrato.STATUS_CANCELADO.equals(contrato.getStatus())) {
            item.contratoStatus = Contrato.STATUS_CANCELADO;
        } else {
            item.contratoStatus = item.totalEmAtraso.compareTo(BigDecimal.ZERO) > 0
                    ? Contrato.STATUS_INADIMPLENTE
                    : Contrato.STATUS_ATIVO;
        }

        return item;
    }
}
