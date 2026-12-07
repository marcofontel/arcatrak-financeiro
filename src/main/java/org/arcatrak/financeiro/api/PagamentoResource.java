package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Pagamento;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.PagamentoRepository;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * Registro manual de pagamento -- na Fase 1 nao existe webhook de banco, entao
 * quem concilia e o operador do painel. Marcar o pagamento aqui e o que faz o
 * contrato voltar a "ativo" se estava inadimplente.
 */
@Path("financeiro/pagamentos")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PagamentoResource {

    private final PagamentoRepository pagamentoRepository;
    private final CobrancaRepository cobrancaRepository;

    @Inject
    public PagamentoResource(PagamentoRepository pagamentoRepository, CobrancaRepository cobrancaRepository) {
        this.pagamentoRepository = pagamentoRepository;
        this.cobrancaRepository = cobrancaRepository;
    }

    @POST
    public Response registrar(Pagamento pagamento) {
        Cobranca cobranca = cobrancaRepository.findById(pagamento.getCobrancaId());
        if (cobranca == null) {
            return Response.status(Response.Status.BAD_REQUEST).entity("cobranca nao encontrada").build();
        }
        pagamentoRepository.insert(pagamento);
        cobrancaRepository.updateStatus(cobranca.getId(), Cobranca.STATUS_PAGA);
        return Response.ok().build();
    }
}
