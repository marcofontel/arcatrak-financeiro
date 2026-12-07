package org.arcatrak.financeiro.payment.asaas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.model.AsaasCliente;
import org.arcatrak.financeiro.model.Boleto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.arcatrak.financeiro.payment.BoletoEmitido;
import org.arcatrak.financeiro.payment.DadosCartaoCredito;
import org.arcatrak.financeiro.payment.PaymentProviderPort;
import org.arcatrak.financeiro.payment.ResultadoPagamentoCartao;
import org.arcatrak.financeiro.repository.AsaasClienteRepository;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Integracao com o Asaas (api-sandbox.asaas.com/v3 em homologacao,
 * api.asaas.com/v3 em producao) -- v3, autenticacao via header
 * "access_token" (a apiKey e guardada em CredencialBancaria.clientSecret,
 * reaproveitando o mesmo campo que Itau/BB usam pro segredo OAuth deles).
 *
 * Ao contrario dos providers de Itau/Bradesco/BB (ainda stubs, aguardando
 * credenciamento), este e o primeiro provider genuinamente funcional: cada
 * Cobranca vira um unico Payment no Asaas com billingType=UNDEFINED, o que
 * permite ao cliente pagar por boleto OU Pix nesse mesmo payment (dai
 * emitirBoleto ja devolver tambem os dados de Pix). Cartao de credito e
 * cobrado a parte via pagarComCartao (POST /payments/{id}/payWithCreditCard),
 * que "completa" um payment UNDEFINED existente -- por isso
 * suportaPagamentoCartao() retorna true so aqui.
 *
 * Confirmacao de pagamento e sempre por webhook (ver AsaasWebhookResource),
 * nunca por polling -- consultarStatus existe so pra consulta pontual/manual.
 *
 * Nunca persiste nem loga numero de cartao nem CVV (ver DadosCartaoCredito /
 * ResultadoPagamentoCartao) -- o dado de cartao passa por aqui numa unica
 * chamada e e descartado.
 */
public class AsaasPaymentProvider implements PaymentProviderPort {

    private final String baseUrl;
    private final String apiKey;
    private final ContratoRepository contratoRepository;
    private final BoletoRepository boletoRepository;
    private final ArcatrakServerClient arcatrakServerClient;
    private final AsaasClienteRepository asaasClienteRepository;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AsaasPaymentProvider(
            String baseUrl,
            String apiKey,
            ContratoRepository contratoRepository,
            BoletoRepository boletoRepository,
            ArcatrakServerClient arcatrakServerClient,
            AsaasClienteRepository asaasClienteRepository) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.contratoRepository = contratoRepository;
        this.boletoRepository = boletoRepository;
        this.arcatrakServerClient = arcatrakServerClient;
        this.asaasClienteRepository = asaasClienteRepository;
    }

    @Override
    public BoletoEmitido emitirBoleto(Cobranca cobranca) {
        try {
            Contrato contrato = contratoRepository.findById(cobranca.getContratoId());
            if (contrato == null) {
                throw new IllegalStateException("Contrato " + cobranca.getContratoId() + " nao encontrado");
            }
            String asaasCustomerId = obterOuCriarCustomer(contrato.getClienteId());

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("customer", asaasCustomerId);
            body.put("billingType", "UNDEFINED");
            body.put("value", cobranca.getValor());
            body.put("dueDate", cobranca.getVencimento().toString());
            body.put("description", "Contrato #" + contrato.getId() + " - " + cobranca.getCompetencia());
            body.put("externalReference", String.valueOf(cobranca.getId()));

            JsonNode payment = post("/payments", body);
            String paymentId = payment.get("id").asText();

            String linhaDigitavel = buscarLinhaDigitavel(paymentId);
            PixInfo pix = buscarPix(paymentId);

            return new BoletoEmitido(paymentId, linhaDigitavel, paymentId, pix.payload(), pix.qrCodeBase64());
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Falha ao emitir cobranca Asaas", e);
        }
    }

    @Override
    public String consultarStatus(String nossoNumero) {
        try {
            JsonNode payment = get("/payments/" + nossoNumero);
            return payment.has("status") ? payment.get("status").asText() : "desconhecido";
        } catch (Exception e) {
            throw new RuntimeException("Falha ao consultar status da cobranca Asaas " + nossoNumero, e);
        }
    }

    @Override
    public void cancelarBoleto(String nossoNumero) {
        try {
            delete("/payments/" + nossoNumero);
        } catch (Exception e) {
            throw new RuntimeException("Falha ao cancelar cobranca Asaas " + nossoNumero, e);
        }
    }

    @Override
    public boolean suportaPagamentoCartao() {
        return true;
    }

    @Override
    public ResultadoPagamentoCartao pagarComCartao(Cobranca cobranca, DadosCartaoCredito cartao) {
        try {
            Boleto boleto = boletoRepository.findByCobrancaId(cobranca.getId());
            if (boleto == null || boleto.getProviderId() == null) {
                throw new IllegalStateException(
                        "Cobranca " + cobranca.getId() + " nao tem cobranca Asaas associada -- gere o boleto antes");
            }

            Map<String, Object> creditCard = new LinkedHashMap<>();
            creditCard.put("holderName", cartao.getNomeTitular());
            creditCard.put("number", cartao.getNumero());
            creditCard.put("expiryMonth", cartao.getMesValidade());
            creditCard.put("expiryYear", cartao.getAnoValidade());
            creditCard.put("ccv", cartao.getCvv());

            Map<String, Object> holderInfo = new LinkedHashMap<>();
            holderInfo.put("name", cartao.getNomeTitular());
            holderInfo.put("email", cartao.getTitularEmail());
            holderInfo.put("cpfCnpj", cartao.getTitularCpfCnpj());
            holderInfo.put("postalCode", cartao.getTitularCep());
            holderInfo.put("addressNumber", cartao.getTitularNumeroEndereco());
            holderInfo.put("phone", cartao.getTitularTelefone());

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("creditCard", creditCard);
            body.put("creditCardHolderInfo", holderInfo);
            body.put("remoteIp", cartao.getRemoteIp());

            JsonNode result = post("/payments/" + boleto.getProviderId() + "/payWithCreditCard", body);

            String status = result.has("status") ? result.get("status").asText() : null;
            boolean aprovado = "CONFIRMED".equals(status) || "RECEIVED".equals(status);
            JsonNode cc = result.get("creditCard");
            String bandeira = cc != null && cc.has("creditCardBrand") ? cc.get("creditCardBrand").asText() : null;
            String ultimosDigitos =
                    cc != null && cc.has("creditCardNumber") ? cc.get("creditCardNumber").asText() : null;

            return new ResultadoPagamentoCartao(
                    aprovado,
                    status,
                    aprovado ? "Pagamento aprovado" : "Pagamento nao confirmado (status " + status + ")",
                    bandeira,
                    ultimosDigitos);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Falha ao cobrar cartao de credito via Asaas", e);
        }
    }

    /** Reaproveita o customer ja mapeado (asaas_cliente) ou cria um novo no Asaas. */
    private String obterOuCriarCustomer(String clienteId) throws Exception {
        AsaasCliente existente = asaasClienteRepository.findByClienteId(clienteId);
        if (existente != null) {
            return existente.getAsaasCustomerId();
        }

        ClienteDto cliente = arcatrakServerClient.findClienteByUid(clienteId);
        if (cliente == null) {
            throw new IllegalStateException("Cliente " + clienteId + " nao encontrado no arcatrak-server");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", cliente.getNome());
        String cpfCnpj = cliente.getCnpj() != null && !cliente.getCnpj().isBlank()
                ? cliente.getCnpj()
                : cliente.getCpf();
        body.put("cpfCnpj", cpfCnpj);
        body.put("externalReference", clienteId);

        JsonNode customer = post("/customers", body);
        String asaasCustomerId = customer.get("id").asText();

        AsaasCliente asaasCliente = new AsaasCliente();
        asaasCliente.setClienteId(clienteId);
        asaasCliente.setAsaasCustomerId(asaasCustomerId);
        asaasClienteRepository.insert(asaasCliente);

        return asaasCustomerId;
    }

    /** Best-effort: se a linha digitavel ainda nao estiver disponivel, devolve null em vez de falhar a emissao. */
    private String buscarLinhaDigitavel(String paymentId) {
        try {
            JsonNode result = get("/payments/" + paymentId + "/identificationField");
            return result.has("identificationField") ? result.get("identificationField").asText() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Best-effort: mesma logica de buscarLinhaDigitavel, mas pro QR code/copia-e-cola do Pix. */
    private PixInfo buscarPix(String paymentId) {
        try {
            JsonNode result = get("/payments/" + paymentId + "/pixQrCode");
            String payload = result.has("payload") ? result.get("payload").asText() : null;
            String encodedImage = result.has("encodedImage") ? result.get("encodedImage").asText() : null;
            return new PixInfo(payload, encodedImage);
        } catch (Exception e) {
            return new PixInfo(null, null);
        }
    }

    private record PixInfo(String payload, String qrCodeBase64) {
    }

    private JsonNode get(String path) throws Exception {
        HttpRequest request = requestBuilder(path).GET().build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        verificarErro(response, "GET " + path);
        return objectMapper.readTree(response.body());
    }

    private JsonNode post(String path, Map<String, Object> body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = requestBuilder(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        verificarErro(response, "POST " + path);
        return objectMapper.readTree(response.body());
    }

    private void delete(String path) throws Exception {
        HttpRequest request = requestBuilder(path).DELETE().build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        verificarErro(response, "DELETE " + path);
    }

    private HttpRequest.Builder requestBuilder(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("access_token", apiKey)
                .header("Accept", "application/json");
    }

    /** Traduz erro 4xx/5xx do Asaas (corpo {"errors":[{"description": "..."}]}) numa mensagem legivel. */
    private void verificarErro(HttpResponse<String> response, String contexto) throws Exception {
        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            return;
        }
        String mensagem = response.body();
        try {
            JsonNode json = objectMapper.readTree(response.body());
            JsonNode errors = json.get("errors");
            if (errors != null && errors.isArray() && errors.size() > 0 && errors.get(0).has("description")) {
                mensagem = errors.get(0).get("description").asText();
            }
        } catch (Exception ignored) {
            // corpo nao era JSON valido -- usa o body cru mesmo
        }
        throw new RuntimeException("Asaas respondeu " + response.statusCode() + " em " + contexto + ": " + mensagem);
    }
}
