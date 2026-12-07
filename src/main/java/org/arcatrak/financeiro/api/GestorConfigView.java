package org.arcatrak.financeiro.api;

import org.arcatrak.financeiro.model.GestorConfig;

import java.time.Instant;

/** Visao segura de GestorConfig -- a api_key nunca volta em texto claro, so se esta configurada. */
public class GestorConfigView {
    private String empresaSlug;
    private boolean apiKeyConfigurado;
    private Instant atualizadoEm;

    public static GestorConfigView from(GestorConfig config) {
        GestorConfigView view = new GestorConfigView();
        if (config == null) {
            return view;
        }
        view.empresaSlug = config.getEmpresaSlug();
        view.apiKeyConfigurado = config.getApiKey() != null && !config.getApiKey().isBlank();
        view.atualizadoEm = config.getAtualizadoEm();
        return view;
    }

    public String getEmpresaSlug() { return empresaSlug; }
    public boolean isApiKeyConfigurado() { return apiKeyConfigurado; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
