package org.arcatrak.financeiro.payment.bb;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.payment.BoletoEmitido;
import org.arcatrak.financeiro.payment.PaymentProviderPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Base64;
import java.nio.charset.StandardCharsets;

/**
 * Fase 2 -- Banco do Brasil (developers.bb.com.br, "API de Cobranca").
 *
 * O QUE ESTA CONFIRMADO (levantamento de 2026): OAuth2 client_credentials
 * via Basic Auth (client_id:client_secret em base64) no token endpoint
 * https://oauth.bb.com.br/oauth/token (producao) /
 * https://oauth.hm.bb.com.br/oauth/token (homologacao), MAIS um header
 * obrigatorio "gw-dev-app-key" com a chave da aplicacao criada no console
 * app.developers.bb.com.br. Convenio de cobranca precisa existir antes,
 * cadastrado com o gerente da conta (valores de teste de homologacao
 * comumente citados: convenio 3128557, carteira 17, variacao 035 -- SO
 * validos em sandbox, nunca usar em producao).
 *
 * O QUE NAO ESTA CONFIRMADO: se mTLS e obrigatorio especificamente pra API
 * de Cobranca (o portal cita mTLS como topico geral, mas nao achei
 * confirmacao especifica pra este produto); o path exato de registro/
 * consulta/baixa de boleto (bloqueado por login no portal); o schema
 * fechado de status; o payload exato do webhook de "BAIXA OPERACIONAL"
 * (existe, e configuravel por convenio no console, mas o formato completo
 * e comportamento de retry nao puderam ser confirmados sem acesso
 * credenciado).
 *
 * O que ja fica pronto: autenticacao OAuth2 completa (Basic Auth + gw-dev-app-key).
 */
public class BancoDoBrasilPaymentProvider implements PaymentProviderPort {

    private final String baseUrl;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final String appKey;
    private final String convenio;
    private final String carteira;
    private final String variacaoCarteira;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public BancoDoBrasilPaymentProvider(
            String baseUrl, String tokenUrl, String clientId, String clientSecret, String appKey,
            String convenio, String carteira, String variacaoCarteira) {
        this.baseUrl = baseUrl;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.appKey = appKey;
        this.convenio = convenio;
        this.carteira = carteira;
        this.variacaoCarteira = variacaoCarteira;
    }

    @Override
    public BoletoEmitido emitirBoleto(Cobranca cobranca) {
        throw new UnsupportedOperationException(
                "BB: path oficial de registro de boleto (dentro de " + baseUrl + ") nao esta publicamente "
                        + "documentado sem login em developers.bb.com.br. Convenio " + convenio
                        + ", carteira " + carteira + ", variacao " + variacaoCarteira
                        + " ja configurados e prontos pra uso assim que o path/schema oficial for confirmado.");
    }

    @Override
    public String consultarStatus(String nossoNumero) {
        throw new UnsupportedOperationException(
                "BB: endpoint de consulta de boleto/cobranca nao confirmado publicamente -- "
                        + "requer acesso credenciado ao portal developers.bb.com.br.");
    }

    @Override
    public void cancelarBoleto(String nossoNumero) {
        throw new UnsupportedOperationException(
                "BB: endpoint de baixa/cancelamento nao confirmado publicamente -- "
                        + "requer acesso credenciado ao portal developers.bb.com.br.");
    }

    /**
     * OAuth2 client_credentials via Basic Auth + header gw-dev-app-key --
     * isto ESTA confirmado pela documentacao/exemplos oficiais do BB e pode
     * ser usado assim que houver client_id/client_secret/appKey reais.
     */
    String obterTokenOAuth() throws Exception {
        String credenciais = Base64.getEncoder().encodeToString(
                (clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(tokenUrl))
                .header("Authorization", "Basic " + credenciais)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("gw-dev-app-key", appKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        "grant_type=client_credentials&scope=cobrancas.boletos-info+cobrancas.boletos-requisicao"))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("BB OAuth respondeu " + response.statusCode() + ": " + response.body());
        }
        JsonNode json = objectMapper.readTree(response.body());
        return json.get("access_token").asText();
    }
}
