package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.GestorChecagemAgenda;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Agenda da checagem automatica do Gestor, uma linha por empresa -- mesmo
 * upsert H2/MySQL do GestorConfigRepository.
 */
public class GestorChecagemAgendaRepository {

    private final DataSource dataSource;

    public GestorChecagemAgendaRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public GestorChecagemAgenda buscar(String empresaId) {
        List<GestorChecagemAgenda> lista = consultar(
                "SELECT * FROM gestor_checagem_agenda WHERE empresa_id = ?", empresaId);
        return lista.isEmpty() ? null : lista.get(0);
    }

    public List<GestorChecagemAgenda> listarAtivas() {
        return consultar("SELECT * FROM gestor_checagem_agenda WHERE ativo = ?", true);
    }

    public void salvar(GestorChecagemAgenda agenda) {
        try (Connection connection = dataSource.getConnection()) {
            String produto = connection.getMetaData().getDatabaseProductName();
            String sql = produto != null && produto.toLowerCase().contains("mysql")
                    ? "INSERT INTO gestor_checagem_agenda (empresa_id, ativo, horario, dias_atraso, "
                            + "atualizado_por, atualizado_em) VALUES (?, ?, ?, ?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE ativo = VALUES(ativo), horario = VALUES(horario), "
                            + "dias_atraso = VALUES(dias_atraso), atualizado_por = VALUES(atualizado_por), "
                            + "atualizado_em = VALUES(atualizado_em)"
                    : "MERGE INTO gestor_checagem_agenda (empresa_id, ativo, horario, dias_atraso, "
                            + "atualizado_por, atualizado_em) KEY (empresa_id) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, agenda.getEmpresaId());
                statement.setBoolean(2, agenda.isAtivo());
                statement.setString(3, agenda.getHorario());
                statement.setInt(4, agenda.getDiasAtraso());
                statement.setString(5, agenda.getAtualizadoPor());
                statement.setTimestamp(6, Timestamp.from(Instant.now()));
                statement.executeUpdate();
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao salvar agenda da checagem do Gestor", e);
        }
    }

    public void marcarExecucao(String empresaId, LocalDate dia) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE gestor_checagem_agenda SET ultima_execucao = ? WHERE empresa_id = ?")) {
            statement.setDate(1, Date.valueOf(dia));
            statement.setString(2, empresaId);
            statement.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException("Falha ao gravar execucao da agenda do Gestor", e);
        }
    }

    private List<GestorChecagemAgenda> consultar(String sql, Object parametro) {
        List<GestorChecagemAgenda> lista = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, parametro);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    lista.add(map(rs));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao consultar agenda da checagem do Gestor", e);
        }
        return lista;
    }

    private GestorChecagemAgenda map(ResultSet rs) throws Exception {
        GestorChecagemAgenda agenda = new GestorChecagemAgenda();
        agenda.setEmpresaId(rs.getString("empresa_id"));
        agenda.setAtivo(rs.getBoolean("ativo"));
        agenda.setHorario(rs.getString("horario"));
        agenda.setDiasAtraso(rs.getInt("dias_atraso"));
        Date ultima = rs.getDate("ultima_execucao");
        agenda.setUltimaExecucao(ultima != null ? ultima.toLocalDate() : null);
        agenda.setAtualizadoPor(rs.getString("atualizado_por"));
        Timestamp atualizadoEm = rs.getTimestamp("atualizado_em");
        agenda.setAtualizadoEm(atualizadoEm != null ? atualizadoEm.toInstant() : null);
        return agenda;
    }
}
