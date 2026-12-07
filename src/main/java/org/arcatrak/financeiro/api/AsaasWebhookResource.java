package org.arcatrak.financeiro.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import org.arcatrak.financeiro.model.Boleto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.CredencialBancaria;
import org.arcatrak.financeiro.model.Pagamento;
import org.arcatrak.financeiro.repository.AsaasWebhookEventoRepository;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.CredencialBancariaRepository;
import org.arcatrak.financeiro.repository.PagamentoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Recebe as notificacoes de pagamento do Asaas (configurado no painel deles
 * em "Integracoes > Webhooks", apontando pra esta URL). Confirmacao de
 * pagamento e SEMPRE por aqui, nunca por polling (ver AsaasPaymentProvider).
 *
 * Autenticacao: o Asaas manda de volta, em cada notificacao, o mesmo token
 * configurado na hora de cadastrar o webhook no painel deles -- no header
 * "asaas-access-token". Validamos contra CredencialBancaria(asaas).webhookAuthToken.
 *
 * Idempotencia: a documentacao do Asaas e explicita que a entrega e "ao
 * menos uma vez" (o mesmo evento pode chegar mais de uma vez) -- por isso
 * cada notificacao so e processada uma vez (ver AsaasWebhookEventoRepository).
 * Sempre respondemos 200 depois de validar o token, mesmo pra eventos
 * ignorados/duplicados/nao mapeados, pra evitar reenvio desnecessario.
 */
@Path("financeiro/webhooks/asaas")
@Consumes(MediaType.APPLICATION_JSON)
public class AsaasWebhookResource {

    private static final Logger LOGGER = LoggerFactory.getLogger(AsaasWebhookResource.class);

    private final CredencialBancariaRepository credencialBancariaRepository;
    private final BoletoRepository boletoRepository;
    private final CobrancaRepository cobrancaRepository;
    private final PagamentoRepository pagamentoRepository;
    private final AsaasWebhookEventoRepository asaasWebhookEventoRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Inject
    public AsaasWebhookResource(
            CredencialBancariaRepository credencialBancariaRepository,
            BoletoRepository boletoRepository,
            CobrancaRepository cobrancaRepository,
            PagamentoRepository pagamentoRepository,
            AsaasWebhookEventoRepository asaasWebhookEventoRepository) {
        this.credencialBancariaRepository = credencialBancariaRepository;
        this.boletoRepository = boletoRepository;
        this.cobrancaRepository = cobrancaRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.asaasWebhookEventoRepository = asaasWebhookEventoRepository;
    }

    @POST
    public Response receber(@HeaderParam("asaas-access-token") String tokenRecebido, String corpoBruto) {
        CredencialBancaria credencial = credencialBancariaRepository.findByBanco(CredencialBancaria.BANCO_ASAAS);
        if (credencial == null || isBlank(credencial.getWebhookAuthToken())) {
            LOGGER.warn("Webhook Asaas recebido mas nenhum webhookAuthToken esta configurado -- rejeitando");
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        if (tokenRecebido == null || !tokenRecebido.equals(credencial.getWebhookAuthToken())) {
            LOGGER.warn("Webhook Asaas recebido com token invalido");
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        JsonNode raiz;
        try {
            raiz = objectMapper.readTree(corpoBruto);
        } catch (Exception e) {
            LOGGER.warn("Webhook Asaas com corpo que nao e JSON valido", e);
            return Response.ok().build();
        }

        String eventoId = idempotencyKey(raiz);
        if (!asaasWebhookEventoRepository.registrarSeNovo(eventoId)) {
            LOGGER.info("Webhook Asaas {} ja processado -- ignorando repeticao", eventoId);
            return Response.ok().build();
        }

        try {
            processar(raiz);
        } catch (Exception e) {
            // Nao propaga o erro pro Asaas como 4xx/5xx (o que causaria reenvio
            // infinito do mesmo evento) -- so loga. O evento fica marcado como
            // processado; qualquer correcao necessaria e feita manualmente.
            LOGGER.error("Falha ao processar webhook Asaas {}", eventoId, e);
        }
        return Response.ok().build();
    }

    private void processar(JsonNode raiz) {
        String evento = raiz.has("event") ? raiz.get("event").asText() : null;
        JsonNode paymentNode = raiz.get("payment");
        if (evento == null || paymentNode == null || !paymentNode.has("id")) {
            LOGGER.warn("Webhook Asaas sem 'event'/'payment.id' -- ignorando: {}", raiz);
            return;
        }
        String providerId = paymentNode.get("id").asText();

        Boleto boleto = boletoRepository.findByProviderId(providerId);
        if (boleto == null) {
            LOGGER.warn("Webhook Asaas para payment {} nao corresponde a nenhum boleto conhecido", providerId);
            return;
        }
        Cobranca cobranca = cobrancaRepository.findById(boleto.getCobrancaId());
        if (cobranca == null) {
            LOGGER.warn("Boleto {} nao tem cobranca correspondente (cobranca_id={})",
                    boleto.getId(), boleto.getCobrancaId());
            return;
        }

        switch (evento) {
            case "PAYMENT_CONFIRMED":
            case "PAYMENT_RECEIVED":
                confirmarPagamento(cobranca, paymentNode);
                break;
            case "PAYMENT_OVERDUE":
                if (Cobranca.STATUS_PENDENTE.equals(cobranca.getStatus())) {
                    cobrancaRepository.updateStatus(cobranca.getId(), Cobranca.STATUS_ATRASADA);
                }
                break;
            case "PAYMENT_DELETED":
            case "PAYMENT_REFUNDED":
                cobrancaRepository.updateStatus(cobranca.getId(), Cobranca.STATUS_CANCELADA);
                break;
            case "PAYMENT_RESTORED":
                if (Cobranca.STATUS_CANCELADA.equals(cobranca.getStatus())) {
                    cobrancaRepository.updateStatus(cobranca.getId(), Cobranca.STATUS_PENDENTE);
                }
                break;
            default:
                // PAYMENT_CREATED/UPDATED/ANTICIPATED/etc. -- nao mudam o status da cobranca aqui.
                LOGGER.info("Webhook Asaas evento {} recebido pra payment {} -- nenhuma acao definida", evento,
                        providerId);
        }
    }

    /** Ja paga -- nao insere Pagamento de novo (evita duplicar em caso de CONFIRMED seguido de RECEIVED). */
    private void confirmarPagamento(Cobranca cobranca, JsonNode paymentNode) {
        if (Cobranca.STATUS_PAGA.equals(cobranca.getStatus())) {
            return;
        }
        cobrancaRepository.updateStatus(cobranca.getId(), Cobranca.STATUS_PAGA);

        Pagamento pagamento = new Pagamento();
        pagamento.setCobrancaId(cobranca.getId());
        pagamento.setValorPago(valorPago(paymentNode, cobranca));
        pagamento.setDataPagamento(LocalDate.now());
        pagamento.setForma("asaas");
        pagamentoRepository.insert(pagamento);
    }

    private BigDecimal valorPago(JsonNode paymentNode, Cobranca cobranca) {
        if (paymentNode.has("value") && paymentNode.get("value").isNumber()) {
            return paymentNode.get("value").decimalValue();
        }
        return cobranca.getValor();
    }

    /**
     * O Asaas manda um "id" proprio da notificacao (nao confundir com o id do
     * payment) em versoes recentes -- usamos ele quando presente. Se nao vier
     * (ou vier vazio), cai num fallback deriva do proprio conteudo do evento,
     * que ainda protege contra reenvio identico (mesmo que nao contra um
     * reenvio com timestamp diferente, caso exista).
     */
    private String idempotencyKey(JsonNode raiz) {
        if (raiz.has("id") && !raiz.get("id").asText().isBlank()) {
            return raiz.get("id").asText();
        }
        String evento = raiz.has("event") ? raiz.get("event").asText() : "?";
        String paymentId = raiz.has("payment") && raiz.get("payment").has("id")
                ? raiz.get("payment").get("id").asText()
                : "?";
        String status = raiz.has("payment") && raiz.get("payment").has("status")
                ? raiz.get("payment").get("status").asText()
                : "?";
        return evento + ":" + paymentId + ":" + status;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
