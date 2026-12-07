package org.arcatrak.financeiro.integration.gestor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.arcatrak.financeiro.model.GestorConfig;
import org.arcatrak.financeiro.repository.GestorConfigRepository;
import org.arcatrak.financeiro.repository.GestorLeituraContratosRepository;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Cliente HTTP somente leitura (+ geracao de link) pra API do Gestor
 * (WebDataSoft) -- NAO confundir com ArcatrakServerClient (arcatrak-server,
 * cliente/veiculo do proprio negocio) nem com PaymentProviderPort (bancos
 * que ESTE sistema usa pra emitir boleto). O Gestor e um sistema de
 * terceiros que ja gerencia contrato/parcela de clientes especificos --
 * aqui consultamos ao vivo; a unica coisa guardada e a ultima lista de
 * contratos de cada cliente, em segundo plano (ver
 * GestorLeituraContratosRepository), so pra leitura no cadastro do veiculo.
 *
 * Autenticacao: header "Authorization: Bearer gst_...". URL base:
 * https://api.webdatasoft.com.br/gestor/{empresa}/v1 -- {empresa} e o slug
 * configurado em GestorConfig (cadastrado pelo frontend, sem precisar
 * reiniciar o servico -- ver GestorConfigRepository).
 *
 * Toda chamada passa pelo GestorLimitador (limite do Gestor dividido entre
 * login, app, tela web e checagem em lote): o padrao e prioridade ALTA; a
 * checagem em lote chama dentro de [emBaixaPrioridade] e a inadimplencia do
 * login dentro de [comPrazo] (URGENTE). Um 429 nao volta direto pra quem
 * pediu -- a chamada espera e tenta de novo (ver [enviar]). GETs iguais ao
 * mesmo tempo viram uma chamada so (ver [get]).
 */
public class GestorClient {

    private static final String BASE_URL_TEMPLATE = "https://api.webdatasoft.com.br/gestor/%s/v1";
    private static final DateTimeFormatter DATETIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Esperas entre as novas tentativas de uma chamada ALTA que levou 429 (~20 s no total). */
    private static final long[] ESPERAS_429_ALTA_MS = {2_000, 4_000, 6_000, 8_000};
    /** Espera da URGENTE entre tentativas no 429 -- enquanto couber no prazo. */
    private static final long ESPERA_429_URGENTE_MS = 1_000;
    private static final int TENTATIVAS_429_BAIXA = 2;
    /** Quanto a checagem em lote fica parada depois de um 429. */
    private static final long PAUSA_BAIXA_429_MS = 30_000;

    /** Prioridade e prazo (instante em ms, 0 = sem prazo) das chamadas desta thread. */
    private record Contexto(GestorPrioridade prioridade, long prazo) { }

    private static final Contexto PADRAO = new Contexto(GestorPrioridade.ALTA, 0);
    private static final ThreadLocal<Contexto> CONTEXTO = ThreadLocal.withInitial(() -> PADRAO);

    /** Codigo que o arcatrak-server trata como "limite" e repete depois sozinho. */
    private static final int STATUS_LIMITE = 429;

    /** Bloco que faz chamadas ao Gestor (pode lancar excecao checada). */
    public interface Chamada<T> {
        T executar() throws Exception;
    }

    /** GET em andamento, pra quem pedir o mesmo ao mesmo tempo esperar a resposta dele. */
    private record EmAndamento(GestorPrioridade prioridade, CompletableFuture<JsonNode> resposta) { }

    private final GestorConfigRepository gestorConfigRepository;
    private final GestorLeituraContratosRepository leituraContratosRepository;
    private final GestorLimitador limitador = new GestorLimitador();
    private final ConcurrentHashMap<String, EmAndamento> emAndamento = new ConcurrentHashMap<>();
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GestorClient(GestorConfigRepository gestorConfigRepository,
                        GestorLeituraContratosRepository leituraContratosRepository) {
        this.gestorConfigRepository = gestorConfigRepository;
        this.leituraContratosRepository = leituraContratosRepository;
    }

    /** Roda [chamada] com as chamadas ao Gestor em prioridade baixa (checagem em lote). */
    public static <T> T emBaixaPrioridade(Supplier<T> chamada) {
        try {
            return com(new Contexto(GestorPrioridade.BAIXA, 0), chamada::get);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Roda [chamada] com as chamadas ao Gestor URGENTES e com [prazo] a
     * partir de agora: nenhuma espera (fila, 429, resposta lenta) passa
     * dele -- se nao couber, a chamada falha na hora com 429.
     */
    public static <T> T comPrazo(Duration prazo, Chamada<T> chamada) throws Exception {
        return com(new Contexto(GestorPrioridade.URGENTE, System.currentTimeMillis() + prazo.toMillis()), chamada);
    }

    private static <T> T com(Contexto contexto, Chamada<T> chamada) throws Exception {
        Contexto antes = CONTEXTO.get();
        CONTEXTO.set(contexto);
        try {
            return chamada.executar();
        } finally {
            CONTEXTO.set(antes);
        }
    }

    private static GestorApiException prazoEsgotado() {
        return new GestorApiException(STATUS_LIMITE, "gestor_fila_cheia",
                "Consulta ao Gestor não coube no prazo; tente de novo em instantes");
    }

    public GestorCliente buscarCliente(String documento) {
        JsonNode data = get("/clientes/" + limparDocumento(documento));
        return parseCliente(data);
    }

    public List<GestorContrato> listarContratos(String documento) {
        JsonNode data = get("/clientes/" + limparDocumento(documento) + "/contratos");
        List<GestorContrato> resultado = new ArrayList<>();
        if (data != null && data.isArray()) {
            for (JsonNode node : data) {
                resultado.add(parseContrato(node));
            }
        }
        if (leituraContratosRepository != null) {
            leituraContratosRepository.salvarEmSegundoPlano(limparDocumento(documento), resultado);
        }
        return resultado;
    }

    public GestorContratoComParcelas listarParcelas(String documento, String numeroContrato, List<String> status) {
        String caminho = "/clientes/" + limparDocumento(documento) + "/contratos/" + numeroContrato + "/parcelas";
        if (status != null && !status.isEmpty()) {
            caminho += "?status=" + urlEncode(String.join(",", status));
        }
        JsonNode data = get(caminho);
        GestorContratoComParcelas resultado = new GestorContratoComParcelas();
        resultado.setContract(parseContrato(data.get("contract")));
        List<GestorParcela> parcelas = new ArrayList<>();
        JsonNode plots = data.get("plots");
        if (plots != null && plots.isArray()) {
            for (JsonNode node : plots) {
                parcelas.add(parseParcela(node));
            }
        }
        resultado.setPlots(parcelas);
        return resultado;
    }

    public GestorLinkPagamento gerarLink(String documento, Long plotId, Integer validityDays, boolean semValidade) {
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        if (plotId != null) {
            body.put("plot_id", plotId);
        }
        if (semValidade) {
            body.put("validity_days", null);
        } else if (validityDays != null) {
            body.put("validity_days", validityDays);
        }
        JsonNode data = post("/clientes/" + limparDocumento(documento) + "/links", body);
        return parseLink(data);
    }

    /** CPF/CNPJ sem mascara -- a documentacao e explicita que a barra do CNPJ quebra a URL. */
    private String limparDocumento(String documento) {
        return documento == null ? "" : documento.replaceAll("\\D", "");
    }

    private String baseUrl() {
        GestorConfig config = gestorConfigRepository.buscar();
        if (config == null || isBlank(config.getEmpresaSlug()) || isBlank(config.getApiKey())) {
            throw new IllegalStateException(
                    "Gestor nao configurado -- cadastre a chave de acesso e o slug da empresa antes de consultar");
        }
        // -Dgestor.baseUrlTemplate=http://127.0.0.1:porta/gestor/%s/v1 so pra testar com um Gestor falso.
        return String.format(System.getProperty("gestor.baseUrlTemplate", BASE_URL_TEMPLATE), config.getEmpresaSlug());
    }

    private String apiKey() {
        GestorConfig config = gestorConfigRepository.buscar();
        return config != null ? config.getApiKey() : null;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String urlEncode(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    /**
     * GET com junção: se o mesmo GET ja esta em andamento (ex: a
     * inadimplencia do login e a tela de Boletos do app pedindo os contratos
     * do mesmo cliente), espera a resposta dele em vez de chamar o Gestor de
     * novo. Nao e cache -- nada fica guardado depois da resposta. So
     * aproveita uma chamada de prioridade igual ou maior (uma da checagem em
     * lote nao segura o login).
     */
    private JsonNode get(String caminho) {
        String url = baseUrl() + caminho;
        Contexto contexto = CONTEXTO.get();
        EmAndamento novo = new EmAndamento(contexto.prioridade(), new CompletableFuture<>());
        EmAndamento existente = emAndamento.putIfAbsent(url, novo);
        if (existente != null && existente.prioridade().ordinal() <= contexto.prioridade().ordinal()) {
            return aguardarResposta(existente, contexto);
        }
        boolean registrado = existente == null;
        try {
            JsonNode resposta = buscar(url, contexto);
            if (registrado) {
                novo.resposta().complete(resposta);
            }
            return resposta;
        } catch (RuntimeException e) {
            if (registrado) {
                novo.resposta().completeExceptionally(e);
            }
            throw e;
        } finally {
            if (registrado) {
                emAndamento.remove(url, novo);
            }
        }
    }

    private JsonNode aguardarResposta(EmAndamento existente, Contexto contexto) {
        try {
            if (contexto.prazo() > 0) {
                long resta = contexto.prazo() - System.currentTimeMillis();
                if (resta <= 0) {
                    throw prazoEsgotado();
                }
                return existente.resposta().get(resta, TimeUnit.MILLISECONDS);
            }
            return existente.resposta().get();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException causa) {
                throw causa;
            }
            throw new GestorApiException(502, "gestor_unreachable", "Falha ao falar com o Gestor: " + e.getMessage());
        } catch (TimeoutException e) {
            throw prazoEsgotado();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GestorApiException(502, "gestor_unreachable", "Consulta ao Gestor interrompida");
        }
    }

    private JsonNode buscar(String url, Contexto contexto) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + apiKey())
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            return corpoOuErro(enviar(request, contexto));
        } catch (IllegalStateException | GestorApiException e) {
            throw e;
        } catch (Exception e) {
            throw new GestorApiException(502, "gestor_unreachable", "Falha ao falar com o Gestor: " + e.getMessage());
        }
    }

    private JsonNode post(String caminho, java.util.Map<String, Object> body) {
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + caminho))
                    .header("Authorization", "Bearer " + apiKey())
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            return corpoOuErro(enviar(request, CONTEXTO.get()));
        } catch (IllegalStateException | GestorApiException e) {
            throw e;
        } catch (Exception e) {
            throw new GestorApiException(502, "gestor_unreachable", "Falha ao falar com o Gestor: " + e.getMessage());
        }
    }

    /**
     * Espera a vez no limitador e envia. No 429 (limite do Gestor estourado)
     * a checagem em lote pausa e a chamada tenta de novo: a URGENTE enquanto
     * couber no prazo, a ALTA ate [ESPERAS_429_ALTA_MS] vezes, a BAIXA ate
     * [TENTATIVAS_429_BAIXA]. Se ainda assim vier 429, devolve a resposta
     * (corpoOuErro vira erro). Com prazo, nem a fila nem a resposta do
     * Gestor passam dele (falha com 429 na hora).
     */
    private HttpResponse<String> enviar(HttpRequest request, Contexto contexto) throws Exception {
        long prazo = contexto.prazo();
        for (int tentativa = 0; ; tentativa++) {
            if (!limitador.aguardar(contexto.prioridade(), prazo)) {
                throw prazoEsgotado();
            }
            HttpRequest envio = request;
            if (prazo > 0) {
                long resta = Math.max(1, prazo - System.currentTimeMillis());
                envio = HttpRequest.newBuilder(request, (nome, valor) -> true)
                        .timeout(Duration.ofMillis(resta))
                        .build();
            }
            HttpResponse<String> response;
            try {
                response = httpClient.send(envio, HttpResponse.BodyHandlers.ofString());
            } catch (HttpTimeoutException e) {
                if (prazo > 0) {
                    throw prazoEsgotado();
                }
                throw e;
            }
            if (response.statusCode() != 429) {
                return response;
            }
            limitador.pausarBaixa(PAUSA_BAIXA_429_MS);
            switch (contexto.prioridade()) {
                case BAIXA -> {
                    if (tentativa >= TENTATIVAS_429_BAIXA) {
                        return response;
                    }
                }
                case ALTA -> {
                    if (tentativa >= ESPERAS_429_ALTA_MS.length) {
                        return response;
                    }
                    Thread.sleep(ESPERAS_429_ALTA_MS[tentativa]);
                }
                case URGENTE -> {
                    if (prazo > 0 && System.currentTimeMillis() + ESPERA_429_URGENTE_MS >= prazo) {
                        return response;
                    }
                    Thread.sleep(ESPERA_429_URGENTE_MS);
                }
            }
        }
    }

    /**
     * A documentacao e explicita: trate qualquer status fora de 200/201 como
     * erro, mesmo quando o corpo nao tiver error.code (ver "Respostas fora
     * do formato padrao" -- rota inexistente devolve {"success":false,...},
     * falha antes de chegar na API devolve {"Api":..., "Error":...}).
     */
    private JsonNode corpoOuErro(HttpResponse<String> response) throws Exception {
        JsonNode body = null;
        try {
            body = objectMapper.readTree(response.body());
        } catch (Exception ignored) {
            // corpo nao era JSON -- trata como erro generico abaixo
        }
        if (response.statusCode() == 200 || response.statusCode() == 201) {
            return body != null ? body.get("data") : null;
        }
        if (body != null && body.has("error")) {
            JsonNode error = body.get("error");
            String code = error.has("code") ? error.get("code").asText() : "unknown_error";
            String message = error.has("message") ? error.get("message").asText() : "Erro desconhecido do Gestor";
            throw new GestorApiException(response.statusCode(), code, message);
        }
        if (body != null && body.has("message")) {
            // Formato de rota inexistente: {"success": false, "message": "...", "data": []}
            throw new GestorApiException(response.statusCode(), "route_not_found", body.get("message").asText());
        }
        if (body != null && body.has("Error")) {
            // Formato de falha antes de chegar na API: {"Api": "...", "Error": "..."}
            throw new GestorApiException(response.statusCode(), "gestor_unreachable", body.get("Error").asText());
        }
        throw new GestorApiException(response.statusCode(), "unknown_error",
                "Gestor respondeu " + response.statusCode() + ": " + response.body());
    }

    private GestorCliente parseCliente(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        GestorCliente cliente = new GestorCliente();
        cliente.setId(longVal(node, "id", 0));
        cliente.setName(text(node, "name"));
        cliente.setDocument(text(node, "document"));
        cliente.setPersonType(text(node, "person_type"));
        cliente.setRg(text(node, "rg"));
        cliente.setBirthDate(date(node, "birth_date"));
        cliente.setGender(text(node, "gender"));
        cliente.setEmail(text(node, "email"));
        cliente.setActive(boolVal(node, "active"));
        cliente.setBlocked(boolVal(node, "blocked"));
        cliente.setNegative(boolVal(node, "negative"));
        cliente.setRegisteredAt(datetime(node, "registered_at"));
        cliente.setRegistrations((int) longVal(node, "registrations", 0));

        JsonNode enderecoNode = node.get("address");
        if (enderecoNode != null && !enderecoNode.isNull()) {
            GestorEndereco endereco = new GestorEndereco();
            endereco.setZipCode(text(enderecoNode, "zip_code"));
            endereco.setStreet(text(enderecoNode, "street"));
            endereco.setNumber(text(enderecoNode, "number"));
            endereco.setComplement(text(enderecoNode, "complement"));
            endereco.setDistrict(text(enderecoNode, "district"));
            endereco.setCity(text(enderecoNode, "city"));
            endereco.setState(text(enderecoNode, "state"));
            cliente.setAddress(endereco);
        }

        List<GestorTelefone> telefones = new ArrayList<>();
        JsonNode phones = node.get("phones");
        if (phones != null && phones.isArray()) {
            for (JsonNode p : phones) {
                GestorTelefone telefone = new GestorTelefone();
                telefone.setNumber(text(p, "number"));
                telefone.setType(text(p, "type"));
                telefone.setDefault(boolVal(p, "default"));
                telefones.add(telefone);
            }
        }
        cliente.setPhones(telefones);
        return cliente;
    }

    private GestorContrato parseContrato(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        GestorContrato contrato = new GestorContrato();
        contrato.setNumber(longVal(node, "number", 0));
        contrato.setNumberFormatted(text(node, "number_formatted"));
        contrato.setStatus(text(node, "status"));
        contrato.setDateStart(date(node, "date_start"));
        contrato.setDateEnd(date(node, "date_end"));
        contrato.setFirstDueDate(date(node, "first_due_date"));
        contrato.setDueDay(intOuNull(node, "due_day"));
        contrato.setInstallments((int) longVal(node, "installments", 0));
        contrato.setMonthlyValue(decimal(node, "monthly_value"));
        contrato.setRenewed(boolVal(node, "renewed"));
        contrato.setRenewedFrom(longOuNull(node, "renewed_from"));
        contrato.setRenewedTo(longOuNull(node, "renewed_to"));
        contrato.setCanceledAt(datetime(node, "canceled_at"));
        contrato.setCancelReason(text(node, "cancel_reason"));

        JsonNode companyNode = node.get("company");
        if (companyNode != null && !companyNode.isNull()) {
            GestorEmpresaRef empresa = new GestorEmpresaRef();
            empresa.setId(longOuNull(companyNode, "id"));
            empresa.setName(text(companyNode, "name"));
            contrato.setCompany(empresa);
        }

        List<GestorVeiculo> veiculos = new ArrayList<>();
        JsonNode vehicles = node.get("vehicles");
        if (vehicles != null && vehicles.isArray()) {
            for (JsonNode v : vehicles) {
                GestorVeiculo veiculo = new GestorVeiculo();
                veiculo.setLicensePlate(text(v, "license_plate"));
                veiculo.setType(text(v, "type"));
                veiculo.setBrand(text(v, "brand"));
                veiculo.setModel(text(v, "model"));
                veiculo.setYear(text(v, "year"));
                veiculo.setColor(text(v, "color"));
                veiculo.setChassis(text(v, "chassis"));
                veiculo.setStatus(text(v, "status"));
                veiculos.add(veiculo);
            }
        }
        contrato.setVehicles(veiculos);

        JsonNode financialNode = node.get("financial");
        if (financialNode != null && !financialNode.isNull()) {
            GestorFinanceiroResumo financeiro = new GestorFinanceiroResumo();
            financeiro.setInstallmentsTotal((int) longVal(financialNode, "installments_total", 0));
            financeiro.setPaid((int) longVal(financialNode, "paid", 0));
            financeiro.setOpen((int) longVal(financialNode, "open", 0));
            financeiro.setOpenAmount(decimal(financialNode, "open_amount"));
            financeiro.setOverdue((int) longVal(financialNode, "overdue", 0));
            financeiro.setOverdueAmount(decimal(financialNode, "overdue_amount"));
            contrato.setFinancial(financeiro);
        }
        return contrato;
    }

    private GestorParcela parseParcela(JsonNode node) {
        GestorParcela parcela = new GestorParcela();
        parcela.setId(longVal(node, "id", 0));
        parcela.setNumber((int) longVal(node, "number", 0));
        parcela.setDueDate(date(node, "due_date"));
        parcela.setAmount(decimal(node, "amount"));
        parcela.setStatus(text(node, "status"));
        parcela.setPaid(boolVal(node, "paid"));
        parcela.setPaidAt(date(node, "paid_at"));
        parcela.setPaidAmount(decimal(node, "paid_amount"));
        parcela.setGroupedInto(longOuNull(node, "grouped_into"));
        parcela.setDescription(text(node, "description"));

        JsonNode paymentNode = node.get("payment");
        if (paymentNode != null && !paymentNode.isNull()) {
            GestorPagamentoInfo pagamento = new GestorPagamentoInfo();
            pagamento.setOurNumber(text(paymentNode, "our_number"));
            pagamento.setDigitableLine(text(paymentNode, "digitable_line"));
            pagamento.setBankSlipUrl(text(paymentNode, "bank_slip_url"));
            pagamento.setInvoiceUrl(text(paymentNode, "invoice_url"));
            pagamento.setPixCopyPaste(text(paymentNode, "pix_copy_paste"));
            parcela.setPayment(pagamento);
        }
        return parcela;
    }

    private GestorLinkPagamento parseLink(JsonNode node) {
        GestorLinkPagamento link = new GestorLinkPagamento();
        link.setUrl(text(node, "url"));
        link.setPlotId(longOuNull(node, "plot_id"));
        link.setContractNumber(longOuNull(node, "contract_number"));
        link.setValidityDays(intOuNull(node, "validity_days"));
        link.setExpiresAt(datetime(node, "expires_at"));
        link.setCreatedAt(datetime(node, "created_at"));
        return link;
    }

    private String text(JsonNode node, String campo) {
        return node != null && node.hasNonNull(campo) ? node.get(campo).asText() : null;
    }

    private boolean boolVal(JsonNode node, String campo) {
        return node != null && node.hasNonNull(campo) && node.get(campo).asBoolean();
    }

    private long longVal(JsonNode node, String campo, long padrao) {
        return node != null && node.hasNonNull(campo) ? node.get(campo).asLong() : padrao;
    }

    private Long longOuNull(JsonNode node, String campo) {
        return node != null && node.hasNonNull(campo) ? node.get(campo).asLong() : null;
    }

    private Integer intOuNull(JsonNode node, String campo) {
        return node != null && node.hasNonNull(campo) ? node.get(campo).asInt() : null;
    }

    private BigDecimal decimal(JsonNode node, String campo) {
        return node != null && node.hasNonNull(campo) ? node.get(campo).decimalValue() : null;
    }

    private LocalDate date(JsonNode node, String campo) {
        return node != null && node.hasNonNull(campo) ? LocalDate.parse(node.get(campo).asText()) : null;
    }

    /** Horario de Brasilia, UTC-03:00 fixo -- o Brasil nao usa mais horario de verao desde 2019. */
    private Instant datetime(JsonNode node, String campo) {
        if (node == null || !node.hasNonNull(campo)) {
            return null;
        }
        LocalDateTime local = LocalDateTime.parse(node.get(campo).asText(), DATETIME_FORMAT);
        return local.toInstant(ZoneOffset.ofHours(-3));
    }
}
