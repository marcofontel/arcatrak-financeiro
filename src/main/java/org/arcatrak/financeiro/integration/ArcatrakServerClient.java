package org.arcatrak.financeiro.integration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

/**
 * Cliente HTTP somente leitura para o arcatrak-server. O arcatrak-financeiro
 * nunca grava nada por aqui -- ver secao 09 da estrategia: GET cliente/veiculo
 * e a unica chamada que o financeiro inicia contra o arcatrak-server. O resto
 * (status de contrato) e o arcatrak-server quem consulta, nunca o contrario.
 *
 * O arcatrak-server (SecurityRequestFilter) so aceita autenticacao via
 * header "Authorization: Basic base64(email:senha)" ou cookie de sessao --
 * nao existe Bearer/API key no lado dele. O valor configurado em
 * arcatrak-server.apiKey deve ser a string completa "Basic xxxxx=".
 *
 * Cliente e veiculo sao sempre buscados direto por uid, via rotas dedicadas
 * (GET /api/clientes/uid/{uid} e GET /api/veiculos/uid/{uid}) -- nunca
 * carregando a colecao inteira so pra achar um registro.
 */
public class ArcatrakServerClient {

    private final String baseUrl;
    private final String authorizationHeader;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ArcatrakServerClient(String baseUrl, String authorizationHeader) {
        this.baseUrl = baseUrl;
        this.authorizationHeader = authorizationHeader;
    }

    /**
     * Busca um cliente direto pelo uid (GET /api/clientes/uid/{uid}).
     * Retorna null se o arcatrak-server responder 404 (uid nao existe).
     */
    public ClienteDto findClienteByUid(String uid) throws Exception {
        return getSingle("/api/clientes/uid/" + uid, ClienteDto.class);
    }

    public List<ClienteDto> listClientes() throws Exception {
        return getList("/api/clientes", new TypeReference<List<ClienteDto>>() { });
    }

    public List<VeiculoDto> listVeiculos() throws Exception {
        return getList("/api/veiculos", new TypeReference<List<VeiculoDto>>() { });
    }

    public List<VeiculoDto> listVeiculosDoCliente(String responsavelId) throws Exception {
        return getList("/api/veiculos/cliente/" + responsavelId, new TypeReference<List<VeiculoDto>>() { });
    }

    /** Busca um veiculo direto pelo uid (GET /api/veiculos/uid/{uid}). */
    public VeiculoDto findVeiculoByUid(String uid) throws Exception {
        return getSingle("/api/veiculos/uid/" + uid, VeiculoDto.class);
    }

    private <T> T getSingle(String path, Class<T> type) throws Exception {
        HttpResponse<String> response = send(path);
        if (response.statusCode() == 404) {
            return null;
        }
        if (response.statusCode() != 200) {
            throw new RuntimeException("arcatrak-server respondeu " + response.statusCode() + " para " + path);
        }
        return objectMapper.readValue(response.body(), type);
    }

    private <T> T getList(String path, TypeReference<T> type) throws Exception {
        HttpResponse<String> response = send(path);
        if (response.statusCode() != 200) {
            throw new RuntimeException("arcatrak-server respondeu " + response.statusCode() + " para " + path);
        }
        return objectMapper.readValue(response.body(), type);
    }

    private HttpResponse<String> send(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Authorization", authorizationHeader)
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
