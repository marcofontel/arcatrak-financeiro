package org.arcatrak.financeiro.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Sempre clienteId + veiculoId — nunca só o cliente. Um cliente com N veículos
 * tem até N contratos independentes (ver seção 05 da estratégia).
 */
public class Contrato {

    public static final String STATUS_ATIVO = "ativo";
    public static final String STATUS_INADIMPLENTE = "inadimplente";
    public static final String STATUS_CANCELADO = "cancelado";

    private long id;
    private String clienteId;
    private String veiculoId;
    private String empresaId;
    private BigDecimal valor;
    private int diaVencimento;
    private LocalDate vigenciaInicio;
    private LocalDate vigenciaFim;
    private String status;
    private String banco;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getClienteId() { return clienteId; }
    public void setClienteId(String clienteId) { this.clienteId = clienteId; }

    public String getVeiculoId() { return veiculoId; }
    public void setVeiculoId(String veiculoId) { this.veiculoId = veiculoId; }

    public String getEmpresaId() { return empresaId; }
    public void setEmpresaId(String empresaId) { this.empresaId = empresaId; }

    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }

    public int getDiaVencimento() { return diaVencimento; }
    public void setDiaVencimento(int diaVencimento) { this.diaVencimento = diaVencimento; }

    public LocalDate getVigenciaInicio() { return vigenciaInicio; }
    public void setVigenciaInicio(LocalDate vigenciaInicio) { this.vigenciaInicio = vigenciaInicio; }

    public LocalDate getVigenciaFim() { return vigenciaFim; }
    public void setVigenciaFim(LocalDate vigenciaFim) { this.vigenciaFim = vigenciaFim; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getBanco() { return banco; }
    public void setBanco(String banco) { this.banco = banco; }
}
