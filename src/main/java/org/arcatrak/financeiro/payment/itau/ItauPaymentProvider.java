package org.arcatrak.financeiro.payment.itau;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.payment.BoletoEmitido;
import org.arcatrak.financeiro.payment.PaymentProviderPort;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.FileInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyStore;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Fase 2 -- Itau (devportal.itau.com.br, API "Boletos V3").
 *
 * O QUE ESTA CONFIRMADO (levantamento de 2026, ver secao de fontes na
 * estrategia): OAuth2 client_credentials + mTLS obrigatorio em producao.
 * Token endpoint https://sts.itau.com.br/api/oauth/token, token valido por
 * 300s. Endpoint de boletos: https://boletos.cloud.itau.com.br/boletos/v3/boletos
 * (POST pra registrar, GET pra consultar).
 *
 * O QUE NAO ESTA PUBLICAMENTE DOCUMENTADO (fica atras de login no
 * devportal, so aparece apos credenciamento): o schema JSON exato do
 * payload de registro (nomes de campo oficiais), a lista fechada de status
 * de retorno, o endpoint/payload exato de baixa/cancelamento, e o
 * comportamento garantido do webhook de notificacao
 * (.../boletos/v3/notificacoes_boletos, relatado pela comunidade como
 * instavel). Por isso emitirBoleto/consultarStatus/cancelarBoleto abaixo
 * lancam UnsupportedOperationException -- fica pronto pra completar assim
 * que alguem credenciar a conta no devportal e abrir o Swagger real.
 *
 * O que ja fica pronto e reutilizavel: autenticacao OAuth2+mTLS completa.
 */
public class ItauPaymentProvider implements PaymentProviderPort {

    private static final String BOLETOS_PATH = "/boletos/v3/boletos";

    private final String baseUrl;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final String certPath;
    private final String certPassword;
    private final String carteira;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final AtomicReference<HttpClient> httpClientRef = new AtomicReference<>();

    public ItauPaymentProvider(
            String baseUrl, String tokenUrl, String clientId, String clientSecret,
            String certPath, String certPassword, String carteira) {
        this.baseUrl = baseUrl;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.certPath = certPath;
        this.certPassword = certPassword;
        this.carteira = carteira;
    }

    @Override
    public BoletoEmitido emitirBoleto(Cobranca cobranca) {
        throw new UnsupportedOperationException(
                "Itau: schema oficial do payload de registro (POST " + baseUrl + BOLETOS_PATH + ") "
                        + "nao esta publico -- requer credenciamento em devportal.itau.com.br pra acessar "
                        + "o Swagger real (aba 'especificacao tecnica' da API 'Boletos V3'). Campos conhecidos "
                        + "via integradores (nao oficiais): nosso_numero, seu_numero, valor_titulo/valor_documento, "
                        + "data_vencimento, dados do pagador, carteira (default " + carteira + "), "
                        + "percentual_multa, valor_desconto/data_desconto, valor_mora_juros/data_mora_juros.");
    }

    @Override
    public String consultarStatus(String nossoNumero) {
        throw new UnsupportedOperationException(
                "Itau: GET " + baseUrl + BOLETOS_PATH + " existe e aceita filtros (tipo_data, nome_pagador, "
                        + "view=full), mas a lista fechada de status (registrado/pago/baixado/vencido/protestado) "
                        + "nao esta documentada publicamente -- confirmar apos credenciamento.");
    }

    @Override
    public void cancelarBoleto(String nossoNumero) {
        throw new UnsupportedOperationException(
                "Itau: cancelamento via API e citado como suportado (ate 24h apos registro, segundo integrador "
                        + "Omie), mas o path/metodo exato (provavelmente PATCH/DELETE em "
                        + baseUrl + BOLETOS_PATH + "/{id}) nao esta documentado publicamente.");
    }

    /**
     * OAuth2 client_credentials + mTLS -- isto ESTA confirmado pela
     * documentacao oficial (devportal.itau.com.br/autenticacao-documentacao)
     * e pode ser usado assim que houver certificado/credenciais reais.
     */
    String obterTokenOAuth() throws Exception {
        HttpClient client = httpClient();
        String body = "grant_type=client_credentials"
                + "&client_id=" + clientId
                + "&client_secret=" + clientSecret;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(tokenUrl))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Itau OAuth respondeu " + response.statusCode() + ": " + response.body());
        }
        JsonNode json = objectMapper.readTree(response.body());
        return json.get("access_token").asText();
    }

    /** HttpClient com mTLS: carrega o certificado (.p12/.pfx) configurado em payment.itau.certPath. */
    private HttpClient httpClient() throws Exception {
        HttpClient existing = httpClientRef.get();
        if (existing != null) {
            return existing;
        }
        if (certPath == null || certPath.isBlank()) {
            throw new IllegalStateException(
                    "payment.itau.certPath nao configurado -- necessario certificado mTLS pra falar com o Itau");
        }
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream in = new FileInputStream(certPath)) {
            keyStore.load(in, certPassword.toCharArray());
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, certPassword.toCharArray());

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), null, null);

        HttpClient client = HttpClient.newBuilder().sslContext(sslContext).build();
        httpClientRef.set(client);
        return client;
    }
}
