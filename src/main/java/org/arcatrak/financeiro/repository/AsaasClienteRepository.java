package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.AsaasCliente;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;

public class AsaasClienteRepository {

    private final DataSource dataSource;

    public AsaasClienteRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public AsaasCliente findByClienteId(String clienteId) {
        String sql = "SELECT * FROM asaas_cliente WHERE cliente_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, clienteId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar mapeamento Asaas do cliente " + clienteId, e);
        }
    }

    public void insert(AsaasCliente asaasCliente) {
        String sql = "INSERT INTO asaas_cliente (cliente_id, asaas_customer_id, criado_em) VALUES (?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, asaasCliente.getClienteId());
            statement.setString(2, asaasCliente.getAsaasCustomerId());
            statement.setTimestamp(3, Timestamp.from(Instant.now()));
            statement.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException(
                    "Falha ao gravar mapeamento Asaas do cliente " + asaasCliente.getClienteId(), e);
        }
    }

    private AsaasCliente map(ResultSet rs) throws Exception {
        AsaasCliente asaasCliente = new AsaasCliente();
        asaasCliente.setClienteId(rs.getString("cliente_id"));
        asaasCliente.setAsaasCustomerId(rs.getString("asaas_customer_id"));
        Timestamp criadoEm = rs.getTimestamp("criado_em");
        asaasCliente.setCriadoEm(criadoEm != null ? criadoEm.toInstant() : null);
        return asaasCliente;
    }
}
