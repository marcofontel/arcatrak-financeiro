package org.arcatrak.financeiro.api;

import org.arcatrak.financeiro.model.Boleto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Visao de Boleto enriquecida com contrato/cobranca e com dados reais de
 * cliente/veiculo buscados ao vivo no arcatrak-server -- usada tanto pela
 * gestao interna (lista por veiculo ou carteira toda) quanto pelo app do
 * cliente (lista por clienteId, que o app agrupa por veiculoId/veiculoPlaca).
 * Nunca inclui equipamentoId nem qualquer dado de comando/equipamento.
 */
public class BoletoPainelItem {
    private long boletoId;
    private String provider;
    private String nossoNumero;
    private String linhaDigitavel;
    private String boletoStatus;
    private String pixPayload;
    private String pixQrCodeBase64;

    private long cobrancaId;
    private String competencia;
    private BigDecimal valor;
    private LocalDate vencimento;
    private String cobrancaStatus;
    private long diasAtraso;

    private long contratoId;
    private String clienteId;
    private String clienteNome;
    private String clienteCpfCnpj;
    private String veiculoId;
    private String veiculoPlaca;
    private String veiculoApelido;
    private Boolean veiculoAtivo;
    private boolean veiculoBloqueadoPorInadimplencia;

    private static BoletoPainelItem base(Boleto boleto, Cobranca cobranca, Contrato contrato) {
        BoletoPainelItem item = new BoletoPainelItem();
        item.boletoId = boleto.getId();
        item.provider = boleto.getProvider();
        item.nossoNumero = boleto.getNossoNumero();
        item.linhaDigitavel = boleto.getLinhaDigitavel();
        item.boletoStatus = boleto.getStatus();
        item.pixPayload = boleto.getPixPayload();
        item.pixQrCodeBase64 = boleto.getPixQrCodeBase64();

        item.cobrancaId = cobranca.getId();
        item.competencia = cobranca.getCompetencia();
        item.valor = cobranca.getValor();
        item.vencimento = cobranca.getVencimento();

        boolean vencido = Cobranca.STATUS_PENDENTE.equals(cobranca.getStatus())
                && cobranca.getVencimento().isBefore(LocalDate.now());
        item.diasAtraso = vencido ? ChronoUnit.DAYS.between(cobranca.getVencimento(), LocalDate.now()) : 0;
        item.cobrancaStatus = vencido ? Cobranca.STATUS_ATRASADA : cobranca.getStatus();

        item.contratoId = contrato.getId();
        item.clienteId = contrato.getClienteId();
        item.veiculoId = contrato.getVeiculoId();
        return item;
    }

    public static Builder builder(Boleto boleto, Cobranca cobranca, Contrato contrato) {
        return new Builder(boleto, cobranca, contrato);
    }

    /**
     * Mesma visao, mas pra uma parcela vinda do Gestor -- nao existe Boleto/
     * Cobranca/Contrato local nesse caso (ver GestorOrigemContratoAdapter),
     * entao os campos sao passados direto em vez de extraidos dos modelos
     * locais. boletoId reusa o id da parcela do Gestor (nao ha um id de
     * boleto separado la).
     */
    private static BoletoPainelItem baseGestor(
            long contratoId, String clienteId, String veiculoId,
            long parcelaId, String competencia, BigDecimal valor, LocalDate vencimento,
            String cobrancaStatus, long diasAtraso,
            String nossoNumero, String linhaDigitavel, String pixPayload) {
        BoletoPainelItem item = new BoletoPainelItem();
        item.boletoId = parcelaId;
        item.provider = "gestor";
        item.nossoNumero = nossoNumero;
        item.linhaDigitavel = linhaDigitavel;
        item.boletoStatus = cobrancaStatus;
        item.pixPayload = pixPayload;
        item.pixQrCodeBase64 = null;

        item.cobrancaId = parcelaId;
        item.competencia = competencia;
        item.valor = valor;
        item.vencimento = vencimento;
        item.cobrancaStatus = cobrancaStatus;
        item.diasAtraso = diasAtraso;

        item.contratoId = contratoId;
        item.clienteId = clienteId;
        item.veiculoId = veiculoId;
        return item;
    }

    public static Builder builderGestor(
            long contratoId, String clienteId, String veiculoId,
            long parcelaId, String competencia, BigDecimal valor, LocalDate vencimento,
            String cobrancaStatus, long diasAtraso,
            String nossoNumero, String linhaDigitavel, String pixPayload) {
        return new Builder(baseGestor(
                contratoId, clienteId, veiculoId, parcelaId, competencia, valor, vencimento,
                cobrancaStatus, diasAtraso, nossoNumero, linhaDigitavel, pixPayload));
    }

    public static class Builder {
        private final BoletoPainelItem item;

        private Builder(Boleto boleto, Cobranca cobranca, Contrato contrato) {
            this.item = base(boleto, cobranca, contrato);
        }

        private Builder(BoletoPainelItem item) {
            this.item = item;
        }

        public Builder cliente(String nome, String cpfCnpj) {
            item.clienteNome = nome;
            item.clienteCpfCnpj = cpfCnpj;
            return this;
        }

        public Builder veiculo(String placa, String apelido, Boolean ativo, boolean bloqueadoPorInadimplencia) {
            item.veiculoPlaca = placa;
            item.veiculoApelido = apelido;
            item.veiculoAtivo = ativo;
            item.veiculoBloqueadoPorInadimplencia = bloqueadoPorInadimplencia;
            return this;
        }

        public BoletoPainelItem build() {
            return item;
        }
    }

    public long getBoletoId() { return boletoId; }
    public String getProvider() { return provider; }
    public String getNossoNumero() { return nossoNumero; }
    public String getLinhaDigitavel() { return linhaDigitavel; }
    public String getBoletoStatus() { return boletoStatus; }
    public String getPixPayload() { return pixPayload; }
    public String getPixQrCodeBase64() { return pixQrCodeBase64; }
    public long getCobrancaId() { return cobrancaId; }
    public String getCompetencia() { return competencia; }
    public BigDecimal getValor() { return valor; }
    public LocalDate getVencimento() { return vencimento; }
    public String getCobrancaStatus() { return cobrancaStatus; }
    public long getDiasAtraso() { return diasAtraso; }
    public long getContratoId() { return contratoId; }
    public String getClienteId() { return clienteId; }
    public String getClienteNome() { return clienteNome; }
    public String getClienteCpfCnpj() { return clienteCpfCnpj; }
    public String getVeiculoId() { return veiculoId; }
    public String getVeiculoPlaca() { return veiculoPlaca; }
    public String getVeiculoApelido() { return veiculoApelido; }
    public Boolean getVeiculoAtivo() { return veiculoAtivo; }
    public boolean getVeiculoBloqueadoPorInadimplencia() { return veiculoBloqueadoPorInadimplencia; }
}
