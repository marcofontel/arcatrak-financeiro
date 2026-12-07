package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.Cobranca;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class CobrancaRepository {

    private final DataSource dataSource;

    public CobrancaRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long insert(Cobranca cobranca) {
        String sql = "INSERT INTO cobranca (contrato_id, competencia, valor, vencimento, status) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, cobranca.getContratoId());
            statement.setString(2, cobranca.getCompetencia());
            statement.setBigDecimal(3, cobranca.getValor());
            statement.setObject(4, cobranca.getVencimento());
            statement.setString(5, cobranca.getStatus());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao inserir cobranca", e);
        }
    }

    public List<Cobranca> findByContratoId(long contratoId) {
        String sql = "SELECT * FROM cobranca WHERE contrato_id = ? ORDER BY vencimento DESC";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, contratoId);
            try (ResultSet rs = statement.executeQuery()) {
                List<Cobranca> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar cobrancas do contrato " + contratoId, e);
        }
    }

    public Cobranca findById(long id) {
        String sql = "SELECT * FROM cobranca WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar cobranca " + id, e);
        }
    }

    public void updateStatus(long id, String status) {
        String sql = "UPDATE cobranca SET status = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException("Falha ao atualizar status da cobranca " + id, e);
        }
    }

    private Cobranca map(ResultSet rs) throws Exception {
        Cobranca cobranca = new Cobranca();
        cobranca.setId(rs.getLong("id"));
        cobranca.setContratoId(rs.getLong("contrato_id"));
        cobranca.setCompetencia(rs.getString("competencia"));
        cobranca.setValor(rs.getBigDecimal("valor"));
        cobranca.setVencimento(rs.getObject("vencimento", LocalDate.class));
        cobranca.setStatus(rs.getString("status"));
        return cobranca;
    }
}
