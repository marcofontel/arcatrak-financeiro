package org.arcatrak.financeiro.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.arcatrak.financeiro.integration.gestor.GestorContrato;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ultima leitura dos contratos de cada cliente no Gestor (uma linha por
 * CPF/CNPJ, sobrescrita a cada leitura) -- a lista completa como o
 * GestorResource devolve, pra aba "Dados contratuais" do veiculo mostrar sem
 * consultar o Gestor de novo. Gravada em segundo plano por
 * [salvarEmSegundoPlano]: quem leu o Gestor (consulta, checagem em lote,
 * origem do contrato) nunca espera nem falha por causa dela.
 */
public class GestorLeituraContratosRepository {

    private static final Logger LOGGER = LoggerFactory.getLogger(GestorLeituraContratosRepository.class);

    /** Leitura guardada: quando foi feita e os contratos (JSON). */
    public record Leitura(Instant lidoEm, JsonNode contratos) { }

    private final DataSource dataSource;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "gestor-leitura-contratos");
        thread.setDaemon(true);
        return thread;
    });

    public GestorLeituraContratosRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void salvarEmSegundoPlano(String documento, List<GestorContrato> contratos) {
        if (documento == null || documento.isBlank()) {
            return;
        }
        Instant lidoEm = Instant.now();
        final String json;
        try {
            json = objectMapper.writeValueAsString(contratos);
        } catch (Exception e) {
            LOGGER.warn("Falha ao serializar a leitura de contratos do Gestor", e);
            return;
        }
        executor.execute(() -> {
            try {
                salvar(documento, json, lidoEm);
            } catch (Exception e) {
                LOGGER.warn("Falha ao gravar a leitura de contratos do Gestor", e);
            }
        });
    }

    private void salvar(String documento, String json, Instant lidoEm) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String produto = connection.getMetaData().getDatabaseProductName();
            String sql = produto != null && produto.toLowerCase().contains("mysql")
                    ? "INSERT INTO gestor_leitura_contratos (documento, contratos_json, lido_em) "
                            + "VALUES (?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE contratos_json = VALUES(contratos_json), "
                            + "lido_em = VALUES(lido_em)"
                    : "MERGE INTO gestor_leitura_contratos (documento, contratos_json, lido_em) "
                            + "KEY (documento) VALUES (?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, documento);
                statement.setString(2, json);
                statement.setTimestamp(3, Timestamp.from(lidoEm));
                statement.executeUpdate();
            }
        }
    }

    public Leitura buscar(String documento) {
        String sql = "SELECT contratos_json, lido_em FROM gestor_leitura_contratos WHERE documento = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, documento);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Timestamp lidoEm = rs.getTimestamp("lido_em");
                return new Leitura(lidoEm != null ? lidoEm.toInstant() : null,
                        objectMapper.readTree(rs.getString("contratos_json")));
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar a leitura de contratos do Gestor", e);
        }
    }

    /**
     * Empresas (company.name) dos contratos da ultima leitura de cada cliente:
     * documento -> nomes sem repetir. Clientes sem empresa ficam de fora.
     */
    public Map<String, List<String>> empresasPorDocumento() {
        String sql = "SELECT documento, contratos_json FROM gestor_leitura_contratos";
        Map<String, List<String>> resultado = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                Set<String> empresas = new LinkedHashSet<>();
                try {
                    for (JsonNode contrato : objectMapper.readTree(rs.getString("contratos_json"))) {
                        String nome = contrato.path("company").path("name").asText("").trim();
                        if (!nome.isEmpty()) {
                            empresas.add(nome);
                        }
                    }
                } catch (Exception e) {
                    LOGGER.warn("Leitura de contratos ilegivel para um documento", e);
                }
                if (!empresas.isEmpty()) {
                    resultado.put(rs.getString("documento"), new ArrayList<>(empresas));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao listar as empresas das leituras do Gestor", e);
        }
        return resultado;
    }

    /**
     * Empresas (company.name) dos contratos da ultima leitura de cada cliente,
     * por placa do veiculo (licensePlate so com letras e numeros, maiusculo):
     * placa -> nomes sem repetir.
     */
    public Map<String, List<String>> empresasPorPlaca() {
        String sql = "SELECT contratos_json FROM gestor_leitura_contratos";
        Map<String, Set<String>> porPlaca = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                try {
                    for (JsonNode contrato : objectMapper.readTree(rs.getString("contratos_json"))) {
                        String nome = contrato.path("company").path("name").asText("").trim();
                        if (nome.isEmpty()) {
                            continue;
                        }
                        for (JsonNode veiculo : contrato.path("vehicles")) {
                            String placa = veiculo.path("licensePlate").asText("")
                                    .replaceAll("[^A-Za-z0-9]", "").toUpperCase();
                            if (!placa.isEmpty()) {
                                porPlaca.computeIfAbsent(placa, k -> new LinkedHashSet<>()).add(nome);
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.warn("Leitura de contratos ilegivel para um documento", e);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao listar as empresas por placa das leituras do Gestor", e);
        }
        Map<String, List<String>> resultado = new LinkedHashMap<>();
        porPlaca.forEach((placa, nomes) -> resultado.put(placa, new ArrayList<>(nomes)));
        return resultado;
    }
}
