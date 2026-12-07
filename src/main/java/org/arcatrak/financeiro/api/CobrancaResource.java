package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.model.Boleto;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.arcatrak.financeiro.payment.BoletoEmitido;
import org.arcatrak.financeiro.payment.DadosCartaoCredito;
import org.arcatrak.financeiro.payment.PaymentProviderFactory;
import org.arcatrak.financeiro.payment.PaymentProviderPort;
import org.arcatrak.financeiro.payment.ResultadoPagamentoCartao;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;

@Path("financeiro/cobrancas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CobrancaResource {

    private final CobrancaRepository cobrancaRepository;
    private final ContratoRepository contratoRepository;
    private final BoletoRepository boletoRepository;
    private final PaymentProviderFactory paymentProviderFactory;

    @Inject
    public CobrancaResource(
            CobrancaRepository cobrancaRepository,
            ContratoRepository contratoRepository,
            BoletoRepository boletoRepository,
            PaymentProviderFactory paymentProviderFactory) {
        this.cobrancaRepository = cobrancaRepository;
        this.contratoRepository = contratoRepository;
        this.boletoRepository = boletoRepository;
        this.paymentProviderFactory = paymentProviderFactory;
    }

    @GET
    public List<Cobranca> list(@QueryParam("contratoId") long contratoId) {
        return cobrancaRepository.findByContratoId(contratoId);
    }

    /**
     * Gera a cobranca do contrato e ja emite o boleto correspondente via
     * PaymentProviderPort -- na Fase 1, o ManualPaymentProvider.
     */
    @POST
    public Response gerar(Cobranca cobranca) {
        Contrato contrato = contratoRepository.findById(cobranca.getContratoId());
        if (contrato == null) {
            return Response.status(Response.Status.BAD_REQUEST).entity("contrato nao encontrado").build();
        }
        cobranca.setStatus(Cobranca.STATUS_PENDENTE);
        long cobrancaId = cobrancaRepository.insert(cobranca);
        cobranca.setId(cobrancaId);

        BoletoEmitido emitido;
        try {
            emitido = paymentProviderFactory.getProvider(contrato.getBanco()).emitirBoleto(cobranca);
        } catch (UnsupportedOperationException e) {
            return Response.status(501).entity(e.getMessage()).build();
        } catch (IllegalStateException e) {
            return Response.status(409).entity(e.getMessage()).build();
        }
        Boleto boleto = new Boleto();
        boleto.setCobrancaId(cobrancaId);
        boleto.setProvider(contrato.getBanco());
        boleto.setNossoNumero(emitido.getNossoNumero());
        boleto.setLinhaDigitavel(emitido.getLinhaDigitavel());
        boleto.setStatus("emitido");
        boleto.setProviderId(emitido.getProviderId());
        boleto.setPixPayload(emitido.getPixPayload());
        boleto.setPixQrCodeBase64(emitido.getPixQrCodeBase64());
        boletoRepository.insert(boleto);

        return Response.ok(cobranca).build();
    }

    /**
     * Cobra o cartao de credito informado (digitado no proprio painel/app --
     * ver DadosCartaoCredito) pra pagar uma cobranca ja emitida. So funciona
     * pro banco do contrato que suportar isso (hoje, so Asaas -- ver
     * PaymentProviderPort.suportaPagamentoCartao). O boleto/Pix continuam
     * validos em paralelo ate o pagamento por cartao ser confirmado.
     */
    @POST
    @Path("{id}/pagar-cartao")
    public Response pagarCartao(
            @PathParam("id") long id, PagarCartaoRequest requisicao, @Context HttpServletRequest httpRequest) {
        Cobranca cobranca = cobrancaRepository.findById(id);
        if (cobranca == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        Contrato contrato = contratoRepository.findById(cobranca.getContratoId());
        if (contrato == null) {
            return Response.status(Response.Status.BAD_REQUEST).entity("contrato nao encontrado").build();
        }

        PaymentProviderPort provider = paymentProviderFactory.getProvider(contrato.getBanco());
        if (!provider.suportaPagamentoCartao()) {
            return Response.status(501)
                    .entity("Banco '" + contrato.getBanco() + "' nao suporta pagamento direto por cartao")
                    .build();
        }

        DadosCartaoCredito cartao = new DadosCartaoCredito(
                requisicao.getNumero(), requisicao.getNomeTitular(),
                requisicao.getMesValidade(), requisicao.getAnoValidade(), requisicao.getCvv(),
                requisicao.getTitularCpfCnpj(), requisicao.getTitularEmail(), requisicao.getTitularTelefone(),
                requisicao.getTitularCep(), requisicao.getTitularNumeroEndereco(),
                httpRequest.getRemoteAddr());

        try {
            ResultadoPagamentoCartao resultado = provider.pagarComCartao(cobranca, cartao);
            return Response.ok(resultado).build();
        } catch (IllegalStateException e) {
            return Response.status(409).entity(e.getMessage()).build();
        } catch (RuntimeException e) {
            return Response.status(502).entity(e.getMessage()).build();
        }
    }
}
