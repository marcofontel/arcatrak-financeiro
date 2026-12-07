package org.arcatrak.financeiro.api;

import org.arcatrak.financeiro.model.CredencialBancaria;

import java.time.Instant;

/**
 * Visao segura de CredencialBancaria pra devolver ao frontend -- nunca
 * inclui clientSecret/certPassword em texto claro, so informa se estao
 * configurados (clientSecretConfigurado/certPasswordConfigurado).
 */
public class CredencialBancariaView {
    private String banco;
    private String clientId;
    private boolean clientSecretConfigurado;
    private String certPath;
    private boolean certPasswordConfigurado;
    private String appKey;
    private String baseUrl;
    private String tokenUrl;
    private String convenio;
    private String carteira;
    private String variacaoCarteira;
    private boolean webhookAuthTokenConfigurado;
    private boolean ativo;
    private Instant atualizadoEm;

    public static CredencialBancariaView from(CredencialBancaria c) {
        CredencialBancariaView view = new CredencialBancariaView();
        view.banco = c.getBanco();
        view.clientId = c.getClientId();
        view.clientSecretConfigurado = c.getClientSecret() != null && !c.getClientSecret().isBlank();
        view.certPath = c.getCertPath();
        view.certPasswordConfigurado = c.getCertPassword() != null && !c.getCertPassword().isBlank();
        view.appKey = c.getAppKey();
        view.baseUrl = c.getBaseUrl();
        view.tokenUrl = c.getTokenUrl();
        view.convenio = c.getConvenio();
        view.carteira = c.getCarteira();
        view.variacaoCarteira = c.getVariacaoCarteira();
        view.webhookAuthTokenConfigurado = c.getWebhookAuthToken() != null && !c.getWebhookAuthToken().isBlank();
        view.ativo = c.isAtivo();
        view.atualizadoEm = c.getAtualizadoEm();
        return view;
    }

    public String getBanco() { return banco; }
    public String getClientId() { return clientId; }
    public boolean isClientSecretConfigurado() { return clientSecretConfigurado; }
    public String getCertPath() { return certPath; }
    public boolean isCertPasswordConfigurado() { return certPasswordConfigurado; }
    public String getAppKey() { return appKey; }
    public String getBaseUrl() { return baseUrl; }
    public String getTokenUrl() { return tokenUrl; }
    public String getConvenio() { return convenio; }
    public String getCarteira() { return carteira; }
    public String getVariacaoCarteira() { return variacaoCarteira; }
    public boolean isWebhookAuthTokenConfigurado() { return webhookAuthTokenConfigurado; }
    public boolean isAtivo() { return ativo; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
