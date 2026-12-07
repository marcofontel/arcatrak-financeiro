package org.arcatrak.financeiro.model;

import java.time.Instant;
import java.util.Set;

/**
 * Credenciais de um banco (itau/bradesco/bb), cadastradas via
 * CredencialBancariaResource (pra permitir gerenciar isso pelo frontend, em
 * vez de exigir editar application.properties e reiniciar o servico).
 * Uma unica linha por banco (PK = banco). "ativo" marca qual banco esta
 * atualmente selecionado como PaymentProviderPort corrente -- so uma linha
 * pode estar ativa por vez (ver CredencialBancariaRepository.ativar()).
 *
 * client_secret e cert_password nunca sao devolvidos em texto claro pela
 * API -- ver CredencialBancariaView, que so informa se estao configurados.
 */
public class CredencialBancaria {

    public static final String BANCO_MANUAL = "manual";
    public static final String BANCO_ITAU = "itau";
    public static final String BANCO_BRADESCO = "bradesco";
    public static final String BANCO_BB = "bb";
    public static final String BANCO_ASAAS = "asaas";

    /** Bancos reconhecidos pelo sistema -- usado tanto pra validar credenciais
     *  quanto pra validar o campo Contrato.banco. */
    public static final Set<String> BANCOS_VALIDOS =
            Set.of(BANCO_MANUAL, BANCO_ITAU, BANCO_BRADESCO, BANCO_BB, BANCO_ASAAS);

    private String banco;
    private String clientId;
    private String clientSecret;
    private String certPath;
    private String certPassword;
    private String appKey;
    private String baseUrl;
    private String tokenUrl;
    private String convenio;
    private String carteira;
    private String variacaoCarteira;
    private String webhookAuthToken;
    private boolean ativo;
    private Instant atualizadoEm;

    public String getBanco() { return banco; }
    public void setBanco(String banco) { this.banco = banco; }

    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }

    public String getClientSecret() { return clientSecret; }
    public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }

    public String getCertPath() { return certPath; }
    public void setCertPath(String certPath) { this.certPath = certPath; }

    public String getCertPassword() { return certPassword; }
    public void setCertPassword(String certPassword) { this.certPassword = certPassword; }

    public String getAppKey() { return appKey; }
    public void setAppKey(String appKey) { this.appKey = appKey; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getTokenUrl() { return tokenUrl; }
    public void setTokenUrl(String tokenUrl) { this.tokenUrl = tokenUrl; }

    public String getConvenio() { return convenio; }
    public void setConvenio(String convenio) { this.convenio = convenio; }

    public String getCarteira() { return carteira; }
    public void setCarteira(String carteira) { this.carteira = carteira; }

    public String getVariacaoCarteira() { return variacaoCarteira; }
    public void setVariacaoCarteira(String variacaoCarteira) { this.variacaoCarteira = variacaoCarteira; }

    /** Token que o Asaas envia no header "asaas-access-token" de cada webhook
     *  -- configurado manualmente igual no painel do Asaas, usado pra validar
     *  que a notificacao realmente veio de la (ver AsaasWebhookResource). */
    public String getWebhookAuthToken() { return webhookAuthToken; }
    public void setWebhookAuthToken(String webhookAuthToken) { this.webhookAuthToken = webhookAuthToken; }

    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    public Instant getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(Instant atualizadoEm) { this.atualizadoEm = atualizadoEm; }
}
