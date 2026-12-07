package org.arcatrak.financeiro.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Espelha so os campos do Cliente do arcatrak-server que o financeiro
 * precisa pra exibir (nome, documento). @JsonIgnoreProperties porque o
 * Cliente real tem dezenas de outros campos (endereco, lemit, etc.) que
 * o financeiro nao usa e nao deve tentar mapear.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ClienteDto {
    private long id;
    private String uid;
    private String nome;
    private String cpf;
    private String cnpj;
    private String empresaId;
    private String origemContrato;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }
    public String getCnpj() { return cnpj; }
    public void setCnpj(String cnpj) { this.cnpj = cnpj; }
    public String getEmpresaId() { return empresaId; }
    public void setEmpresaId(String empresaId) { this.empresaId = empresaId; }
    public String getOrigemContrato() { return origemContrato; }
    public void setOrigemContrato(String origemContrato) { this.origemContrato = origemContrato; }
}
