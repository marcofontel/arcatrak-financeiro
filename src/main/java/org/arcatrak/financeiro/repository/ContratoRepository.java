package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.Contrato;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ContratoRepository {

    private final DataSource dataSource;

    public ContratoRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long insert(Contrato contrato) {
        String sql = "INSERT INTO contrato "
                + "(cliente_id, veiculo_id, empresa_id, valor, dia_vencimento, vigencia_inicio, vigencia_fim, status, banco) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, contrato.getClienteId());
            statement.setString(2, contrato.getVeiculoId());
            statement.setString(3, contrato.getEmpresaId());
            statement.setBigDecimal(4, contrato.getValor());
            statement.setInt(5, contrato.getDiaVencimento());
            statement.setObject(6, contrato.getVigenciaInicio());
            statement.setObject(7, contrato.getVigenciaFim());
            statement.setString(8, contrato.getStatus());
            statement.setString(9, contrato.getBanco());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao inserir contrato", e);
        }
    }

    public List<Contrato> findByVeiculoId(String veiculoId) {
        String sql = "SELECT * FROM contrato WHERE veiculo_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, veiculoId);
            try (ResultSet rs = statement.executeQuery()) {
                List<Contrato> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar contratos por veiculo", e);
        }
    }

    public List<Contrato> findByClienteId(String clienteId) {
        String sql = "SELECT * FROM contrato WHERE cliente_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, clienteId);
            try (ResultSet rs = statement.executeQuery()) {
                List<Contrato> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar contratos por cliente", e);
        }
    }

    public List<Contrato> findAll() {
        String sql = "SELECT * FROM contrato ORDER BY id DESC";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            List<Contrato> result = new ArrayList<>();
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Falha ao listar contratos", e);
        }
    }

    public Contrato findById(long id) {
        String sql = "SELECT * FROM contrato WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar contrato " + id, e);
        }
    }

    public void updateStatus(long id, String status) {
        String sql = "UPDATE contrato SET status = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException("Falha ao atualizar status do contrato " + id, e);
        }
    }

    private Contrato map(ResultSet rs) throws Exception {
        Contrato contrato = new Contrato();
        contrato.setId(rs.getLong("id"));
        contrato.setClienteId(rs.getString("cliente_id"));
        contrato.setVeiculoId(rs.getString("veiculo_id"));
        contrato.setEmpresaId(rs.getString("empresa_id"));
        contrato.setValor(rs.getBigDecimal("valor"));
        contrato.setDiaVencimento(rs.getInt("dia_vencimento"));
        contrato.setVigenciaInicio(rs.getObject("vigencia_inicio", LocalDate.class));
        contrato.setVigenciaFim(rs.getObject("vigencia_fim", LocalDate.class));
        contrato.setStatus(rs.getString("status"));
        contrato.setBanco(rs.getString("banco"));
        return contrato;
    }
}
