package org.arcatrak.financeiro.api;

import org.arcatrak.financeiro.model.Contrato;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Visao de Contrato enriquecida com dados reais de cliente/veiculo buscados
 * ao vivo no arcatrak-server (nome do cliente, placa do veiculo) -- pensada
 * pro painel do frontend, pra nao obrigar a tela a lidar so com ids crus.
 * Nunca inclui equipamentoId nem qualquer dado de comando/equipamento.
 */
public class ContratoPainelItem {
    private long id;
    private String clienteId;
    private String clienteNome;
    private String clienteCpfCnpj;
    private String veiculoId;
    private String veiculoPlaca;
    private String veiculoApelido;
    private Boolean veiculoAtivo;
    private boolean veiculoBloqueadoPorInadimplencia;
    private String empresaId;
    private BigDecimal valor;
    private int diaVencimento;
    private LocalDate vigenciaInicio;
    private LocalDate vigenciaFim;
    private String status;
    private String banco;

    public static ContratoPainelItem semDadosReais(Contrato contrato) {
        ContratoPainelItem item = base(contrato);
        item.clienteNome = "(nao encontrado no arcatrak-server)";
        item.veiculoPlaca = "(nao encontrado no arcatrak-server)";
        return item;
    }

    private static ContratoPainelItem base(Contrato contrato) {
        ContratoPainelItem item = new ContratoPainelItem();
        item.id = contrato.getId();
        item.clienteId = contrato.getClienteId();
        item.veiculoId = contrato.getVeiculoId();
        item.empresaId = contrato.getEmpresaId();
        item.valor = contrato.getValor();
        item.diaVencimento = contrato.getDiaVencimento();
        item.vigenciaInicio = contrato.getVigenciaInicio();
        item.vigenciaFim = contrato.getVigenciaFim();
        item.status = contrato.getStatus();
        item.banco = contrato.getBanco();
        return item;
    }

    public static Builder builder(Contrato contrato) {
        return new Builder(contrato);
    }

    public static class Builder {
        private final ContratoPainelItem item;

        private Builder(Contrato contrato) {
            this.item = base(contrato);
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

        public ContratoPainelItem build() {
            return item;
        }
    }

    public long getId() { return id; }
    public String getClienteId() { return clienteId; }
    public String getClienteNome() { return clienteNome; }
    public String getClienteCpfCnpj() { return clienteCpfCnpj; }
    public String getVeiculoId() { return veiculoId; }
    public String getVeiculoPlaca() { return veiculoPlaca; }
    public String getVeiculoApelido() { return veiculoApelido; }
    public Boolean getVeiculoAtivo() { return veiculoAtivo; }
    public boolean getVeiculoBloqueadoPorInadimplencia() { return veiculoBloqueadoPorInadimplencia; }
    public String getEmpresaId() { return empresaId; }
    public BigDecimal getValor() { return valor; }
    public int getDiaVencimento() { return diaVencimento; }
    public LocalDate getVigenciaInicio() { return vigenciaInicio; }
    public LocalDate getVigenciaFim() { return vigenciaFim; }
    public String getStatus() { return status; }
    public String getBanco() { return banco; }
}
