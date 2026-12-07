package org.arcatrak.financeiro.api;

/**
 * Corpo do POST financeiro/cobrancas/{id}/pagar-cartao -- dados digitados
 * no formulario de cartao do proprio painel/app (ver DadosCartaoCredito:
 * nunca persistidos, so repassados pro provider numa unica chamada).
 * remoteIp NAO vem daqui -- e sempre obtido do proprio request HTTP
 * (ver CobrancaResource.pagarCartao), pra nao depender do cliente informar
 * o IP corretamente.
 */
public class PagarCartaoRequest {
    private String numero;
    private String nomeTitular;
    private String mesValidade;
    private String anoValidade;
    private String cvv;
    private String titularCpfCnpj;
    private String titularEmail;
    private String titularTelefone;
    private String titularCep;
    private String titularNumeroEndereco;

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public String getNomeTitular() { return nomeTitular; }
    public void setNomeTitular(String nomeTitular) { this.nomeTitular = nomeTitular; }

    public String getMesValidade() { return mesValidade; }
    public void setMesValidade(String mesValidade) { this.mesValidade = mesValidade; }

    public String getAnoValidade() { return anoValidade; }
    public void setAnoValidade(String anoValidade) { this.anoValidade = anoValidade; }

    public String getCvv() { return cvv; }
    public void setCvv(String cvv) { this.cvv = cvv; }

    public String getTitularCpfCnpj() { return titularCpfCnpj; }
    public void setTitularCpfCnpj(String titularCpfCnpj) { this.titularCpfCnpj = titularCpfCnpj; }

    public String getTitularEmail() { return titularEmail; }
    public void setTitularEmail(String titularEmail) { this.titularEmail = titularEmail; }

    public String getTitularTelefone() { return titularTelefone; }
    public void setTitularTelefone(String titularTelefone) { this.titularTelefone = titularTelefone; }

    public String getTitularCep() { return titularCep; }
    public void setTitularCep(String titularCep) { this.titularCep = titularCep; }

    public String getTitularNumeroEndereco() { return titularNumeroEndereco; }
    public void setTitularNumeroEndereco(String titularNumeroEndereco) { this.titularNumeroEndereco = titularNumeroEndereco; }
}
