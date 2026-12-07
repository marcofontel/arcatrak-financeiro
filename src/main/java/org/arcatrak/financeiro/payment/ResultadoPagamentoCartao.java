package org.arcatrak.financeiro.payment;

/**
 * Resultado de um pagamento por cartao (pagarComCartao) -- so dados de
 * status/confirmacao, NUNCA numero do cartao nem CVV (que nem chegam a
 * existir depois da chamada pro provider).
 */
public class ResultadoPagamentoCartao {

    private final boolean aprovado;
    private final String status;
    private final String mensagem;
    private final String bandeira;
    private final String ultimosDigitos;

    public ResultadoPagamentoCartao(boolean aprovado, String status, String mensagem,
            String bandeira, String ultimosDigitos) {
        this.aprovado = aprovado;
        this.status = status;
        this.mensagem = mensagem;
        this.bandeira = bandeira;
        this.ultimosDigitos = ultimosDigitos;
    }

    public boolean isAprovado() { return aprovado; }
    public String getStatus() { return status; }
    public String getMensagem() { return mensagem; }
    public String getBandeira() { return bandeira; }
    public String getUltimosDigitos() { return ultimosDigitos; }
}
