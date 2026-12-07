package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.GestorConfig;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;

/**
 * Linha unica (id fixo = 1) com a credencial do Gestor -- mesmo dialeto
 * H2/MySQL do resto do projeto (ver CredencialBancariaRepository).
 */
public class GestorConfigRepository {

    private static final int ID_FIXO = 1;

    private final DataSource dataSource;

    public GestorConfigRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public GestorConfig buscar() {
        String sql = "SELECT * FROM gestor_config WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ID_FIXO);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar configuracao do Gestor", e);
        }
    }

    public void salvar(GestorConfig config) {
        try (Connection connection = dataSource.getConnection()) {
            String produto = connection.getMetaData().getDatabaseProductName();
            String sql = produto != null && produto.toLowerCase().contains("mysql")
                    ? "INSERT INTO gestor_config (id, empresa_slug, api_key, atualizado_em) "
                            + "VALUES (?, ?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE empresa_slug = VALUES(empresa_slug), "
                            + "api_key = VALUES(api_key), atualizado_em = VALUES(atualizado_em)"
                    : "MERGE INTO gestor_config (id, empresa_slug, api_key, atualizado_em) "
                            + "KEY (id) VALUES (?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, ID_FIXO);
                statement.setString(2, config.getEmpresaSlug());
                statement.setString(3, config.getApiKey());
                statement.setTimestamp(4, Timestamp.from(Instant.now()));
                statement.executeUpdate();
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao salvar configuracao do Gestor", e);
        }
    }

    private GestorConfig map(ResultSet rs) throws Exception {
        GestorConfig config = new GestorConfig();
        config.setEmpresaSlug(rs.getString("empresa_slug"));
        config.setApiKey(rs.getString("api_key"));
        Timestamp atualizadoEm = rs.getTimestamp("atualizado_em");
        config.setAtualizadoEm(atualizadoEm != null ? atualizadoEm.toInstant() : null);
        return config;
    }
}
