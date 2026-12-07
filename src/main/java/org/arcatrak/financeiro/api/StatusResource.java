package org.arcatrak.financeiro.api;

import com.google.inject.Inject;
import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.model.Contrato;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Unica rota que o arcatrak-server consulta (secao 09 da estrategia). A
 * iniciativa e sempre dele -- este servico nunca chama o arcatrak-server pra
 * "avisar" nada sobre isso.
 */
@Path("financeiro/contratos/status")
@Produces(MediaType.APPLICATION_JSON)
public class StatusResource {

    private final ContratoRepository contratoRepository;
    private final CobrancaRepository cobrancaRepository;

    @Inject
    public StatusResource(ContratoRepository contratoRepository, CobrancaRepository cobrancaRepository) {
        this.contratoRepository = contratoRepository;
        this.cobrancaRepository = cobrancaRepository;
    }

    @GET
    public Response status(@QueryParam("veiculoId") String veiculoId) {
        List<Contrato> contratos = contratoRepository.findByVeiculoId(veiculoId);
        Contrato ativo = contratos.stream()
                .filter(c -> Contrato.STATUS_ATIVO.equals(c.getStatus())
                        || Contrato.STATUS_INADIMPLENTE.equals(c.getStatus()))
                .findFirst()
                .orElse(null);

        if (ativo == null) {
            return Response.ok(new StatusDto(veiculoId, "sem_contrato", 0)).build();
        }

        long diasAtraso = cobrancaRepository.findByContratoId(ativo.getId()).stream()
                .filter(c -> Cobranca.STATUS_PENDENTE.equals(c.getStatus())
                        && c.getVencimento().isBefore(LocalDate.now()))
                .map(c -> ChronoUnit.DAYS.between(c.getVencimento(), LocalDate.now()))
                .max(Long::compareTo)
                .orElse(0L);

        String status = diasAtraso > 0 ? Contrato.STATUS_INADIMPLENTE : Contrato.STATUS_ATIVO;
        return Response.ok(new StatusDto(veiculoId, status, diasAtraso)).build();
    }

    public static class StatusDto {
        public String veiculoId;
        public String contractStatus;
        public long daysOverdue;

        public StatusDto(String veiculoId, String contractStatus, long daysOverdue) {
            this.veiculoId = veiculoId;
            this.contractStatus = contractStatus;
            this.daysOverdue = daysOverdue;
        }
    }
}
