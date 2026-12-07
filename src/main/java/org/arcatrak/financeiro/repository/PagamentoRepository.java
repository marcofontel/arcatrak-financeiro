package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.Pagamento;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class PagamentoRepository {

    private final DataSource dataSource;

    public PagamentoRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long insert(Pagamento pagamento) {
        String sql = "INSERT INTO pagamento (cobranca_id, valor_pago, data_pagamento, forma) VALUES (?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, pagamento.getCobrancaId());
            statement.setBigDecimal(2, pagamento.getValorPago());
            statement.setObject(3, pagamento.getDataPagamento());
            statement.setString(4, pagamento.getForma());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao inserir pagamento", e);
        }
    }
}
