package org.arcatrak.financeiro.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Espelha so os campos do Veiculo do arcatrak-server que o financeiro
 * precisa pra exibir (placa, apelido, a quem pertence). Nunca inclui
 * equipamentoId nem qualquer campo de comando/engineblock -- ver secao 06
 * da estrategia, o financeiro nao tem relacao com equipamento.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class VeiculoDto {
    private long id;
    private String uid;
    private String placa;
    private String apelido;
    private String modelo;
    private String chassi;
    private String responsavelId;
    private String empresaId;
    // Espelha o status de bloqueio do veiculo no arcatrak-server (ver
    // Veiculo.ativo / Veiculo.bloqueadoPorInadimplencia). So leitura -- o
    // financeiro nunca escreve isso, so exibe. Buscado sempre ao vivo (a
    // mesma chamada GET que ja trazia placa/apelido), nunca cacheado.
    private Boolean ativo;
    private boolean bloqueadoPorInadimplencia;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getPlaca() { return placa; }
    public void setPlaca(String placa) { this.placa = placa; }
    public String getApelido() { return apelido; }
    public void setApelido(String apelido) { this.apelido = apelido; }
    public String getModelo() { return modelo; }
    public void setModelo(String modelo) { this.modelo = modelo; }
    public String getChassi() { return chassi; }
    public void setChassi(String chassi) { this.chassi = chassi; }
    public String getResponsavelId() { return responsavelId; }
    public void setResponsavelId(String responsavelId) { this.responsavelId = responsavelId; }
    public String getEmpresaId() { return empresaId; }
    public void setEmpresaId(String empresaId) { this.empresaId = empresaId; }
    public Boolean getAtivo() { return ativo; }
    public void setAtivo(Boolean ativo) { this.ativo = ativo; }
    public boolean getBloqueadoPorInadimplencia() { return bloqueadoPorInadimplencia; }
    public void setBloqueadoPorInadimplencia(boolean bloqueadoPorInadimplencia) { this.bloqueadoPorInadimplencia = bloqueadoPorInadimplencia; }
}
