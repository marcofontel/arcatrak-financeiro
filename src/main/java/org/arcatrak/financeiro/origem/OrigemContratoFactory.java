package org.arcatrak.financeiro.origem;

import com.google.inject.Inject;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.gestor.GestorClient;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decide, pra um clienteId, qual OrigemContratoAdapter usar -- olhando
 * Cliente.origemContrato no arcatrak-server (buscado ao vivo via
 * ArcatrakServerClient.findClienteByUid, nunca cacheado/persistido aqui).
 * Sem registro nenhum (cliente nao encontrado, campo nulo/desconhecido),
 * cai pra LOCAL -- e o comportamento de sempre, entao nenhum cliente
 * existente muda de comportamento so por esse campo nao estar preenchido.
 *
 * Nao tem bind() explicito no AppModule -- igual ao PaymentProviderFactory,
 * tem um unico construtor @Inject e o Guice resolve via JIT binding.
 */
public class OrigemContratoFactory {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrigemContratoFactory.class);

    private final ArcatrakServerClient arcatrakServerClient;
    private final OrigemContratoAdapter localAdapter;
    private final GestorOrigemContratoAdapter gestorAdapter;

    @Inject
    public OrigemContratoFactory(
            ArcatrakServerClient arcatrakServerClient,
            ContratoRepository contratoRepository,
            CobrancaRepository cobrancaRepository,
            BoletoRepository boletoRepository,
            GestorClient gestorClient) {
        this.arcatrakServerClient = arcatrakServerClient;
        this.localAdapter = new LocalOrigemContratoAdapter(
                contratoRepository, cobrancaRepository, boletoRepository, arcatrakServerClient);
        this.gestorAdapter = new GestorOrigemContratoAdapter(gestorClient, arcatrakServerClient);
    }

    public OrigemContratoAdapter obterAdapter(String clienteId) {
        ClienteDto cliente = null;
        try {
            cliente = arcatrakServerClient.findClienteByUid(clienteId);
        } catch (Exception e) {
            LOGGER.warn("Nao foi possivel consultar o cliente {} no arcatrak-server pra decidir origem do "
                    + "contrato -- usando LOCAL (padrao)", clienteId, e);
        }
        if (cliente != null && "GESTOR".equals(cliente.getOrigemContrato())) {
            return gestorAdapter;
        }
        return localAdapter;
    }

    /** Usado direto pelo InadimplenciaResource, que so atende clientes do Gestor. */
    public GestorOrigemContratoAdapter gestorAdapter() {
        return gestorAdapter;
    }
}
