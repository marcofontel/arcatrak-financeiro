package org.arcatrak.financeiro.payment;

/**
 * Dados de cartao de credito digitados no proprio painel/app (fluxo
 * escolhido no lugar do Checkout hospedado do Asaas) e repassados pro
 * provider numa unica chamada -- NUNCA persistidos nem logados aqui nem em
 * nenhum outro lugar do arcatrak-financeiro. So chega ate aqui pra ser
 * imediatamente encaminhado pro Asaas (POST /payments/{id}/payWithCreditCard)
 * e descartado.
 */
public class DadosCartaoCredito {

    private final String numero;
    private final String nomeTitular;
    private final String mesValidade;
    private final String anoValidade;
    private final String cvv;

    // Dados do titular exigidos pelo Asaas junto com o cartao (creditCardHolderInfo).
    private final String titularCpfCnpj;
    private final String titularEmail;
    private final String titularTelefone;
    private final String titularCep;
    private final String titularNumeroEndereco;

    // IP de quem esta pagando -- exigido pelo Asaas pra analise antifraude.
    private final String remoteIp;

    public DadosCartaoCredito(String numero, String nomeTitular, String mesValidade, String anoValidade,
            String cvv, String titularCpfCnpj, String titularEmail, String titularTelefone,
            String titularCep, String titularNumeroEndereco, String remoteIp) {
        this.numero = numero;
        this.nomeTitular = nomeTitular;
        this.mesValidade = mesValidade;
        this.anoValidade = anoValidade;
        this.cvv = cvv;
        this.titularCpfCnpj = titularCpfCnpj;
        this.titularEmail = titularEmail;
        this.titularTelefone = titularTelefone;
        this.titularCep = titularCep;
        this.titularNumeroEndereco = titularNumeroEndereco;
        this.remoteIp = remoteIp;
    }

    public String getNumero() { return numero; }
    public String getNomeTitular() { return nomeTitular; }
    public String getMesValidade() { return mesValidade; }
    public String getAnoValidade() { return anoValidade; }
    public String getCvv() { return cvv; }
    public String getTitularCpfCnpj() { return titularCpfCnpj; }
    public String getTitularEmail() { return titularEmail; }
    public String getTitularTelefone() { return titularTelefone; }
    public String getTitularCep() { return titularCep; }
    public String getTitularNumeroEndereco() { return titularNumeroEndereco; }
    public String getRemoteIp() { return remoteIp; }
}
