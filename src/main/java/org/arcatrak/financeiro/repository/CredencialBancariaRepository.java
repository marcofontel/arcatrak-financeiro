package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.CredencialBancaria;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class CredencialBancariaRepository {

    private final DataSource dataSource;

    public CredencialBancariaRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // H2 (dev local) usa "MERGE INTO ... KEY (...)" para upsert; MySQL (producao,
    // srv1) nao entende essa sintaxe -- usa "INSERT ... ON DUPLICATE KEY UPDATE".
    // Detectamos o dialeto pela propria conexao (getDatabaseProductName()) para
    // que o MESMO codigo funcione nos dois ambientes sem precisar de config extra.
    private static final String SQL_UPSERT_H2 = "MERGE INTO credencial_bancaria "
            + "(banco, client_id, client_secret, cert_path, cert_password, app_key, base_url, token_url, "
            + " convenio, carteira, variacao_carteira, webhook_auth_token, ativo, atualizado_em) "
            + "KEY (banco) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_UPSERT_MYSQL = "INSERT INTO credencial_bancaria "
            + "(banco, client_id, client_secret, cert_path, cert_password, app_key, base_url, token_url, "
            + " convenio, carteira, variacao_carteira, webhook_auth_token, ativo, atualizado_em) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE "
            + "client_id = VALUES(client_id), client_secret = VALUES(client_secret), "
            + "cert_path = VALUES(cert_path), cert_password = VALUES(cert_password), "
            + "app_key = VALUES(app_key), base_url = VALUES(base_url), token_url = VALUES(token_url), "
            + "convenio = VALUES(convenio), carteira = VALUES(carteira), "
            + "variacao_carteira = VALUES(variacao_carteira), webhook_auth_token = VALUES(webhook_auth_token), "
            + "ativo = VALUES(ativo), "
            + "atualizado_em = VALUES(atualizado_em)";

    /** Cria ou atualiza a linha do banco (upsert por banco). */
    public void salvar(CredencialBancaria credencial) {
        try (Connection connection = dataSource.getConnection()) {
            String produto = connection.getMetaData().getDatabaseProductName();
            String sql = produto != null && produto.toLowerCase().contains("mysql")
                    ? SQL_UPSERT_MYSQL
                    : SQL_UPSERT_H2;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, credencial.getBanco());
                statement.setString(2, credencial.getClientId());
                statement.setString(3, credencial.getClientSecret());
                statement.setString(4, credencial.getCertPath());
                statement.setString(5, credencial.getCertPassword());
                statement.setString(6, credencial.getAppKey());
                statement.setString(7, credencial.getBaseUrl());
                statement.setString(8, credencial.getTokenUrl());
                statement.setString(9, credencial.getConvenio());
                statement.setString(10, credencial.getCarteira());
                statement.setString(11, credencial.getVariacaoCarteira());
                statement.setString(12, credencial.getWebhookAuthToken());
                statement.setBoolean(13, credencial.isAtivo());
                statement.setTimestamp(14, Timestamp.from(Instant.now()));
                statement.executeUpdate();
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao salvar credencial do banco " + credencial.getBanco(), e);
        }
    }

    public CredencialBancaria findByBanco(String banco) {
        String sql = "SELECT * FROM credencial_bancaria WHERE banco = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, banco);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar credencial do banco " + banco, e);
        }
    }

    public List<CredencialBancaria> findAll() {
        String sql = "SELECT * FROM credencial_bancaria ORDER BY banco";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            List<CredencialBancaria> result = new ArrayList<>();
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Falha ao listar credenciais bancarias", e);
        }
    }

    public CredencialBancaria findAtivo() {
        String sql = "SELECT * FROM credencial_bancaria WHERE ativo = TRUE LIMIT 1";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? map(rs) : null;
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar banco ativo", e);
        }
    }

    /**
     * Marca `banco` como ativo -- independente dos outros bancos, que
     * continuam com o `ativo` que ja tinham (nao e mais exclusivo: varios
     * bancos podem estar ativos ao mesmo tempo).
     */
    public void ativar(String banco) {
        setAtivo(banco, true);
    }

    /** Simetrico a {@link #ativar}: desliga so esse banco. */
    public void desativar(String banco) {
        setAtivo(banco, false);
    }

    private void setAtivo(String banco, boolean ativo) {
        String sql = "UPDATE credencial_bancaria SET ativo = ? WHERE banco = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, ativo);
            statement.setString(2, banco);
            int linhas = statement.executeUpdate();
            if (linhas == 0) {
                throw new IllegalArgumentException(
                        "Banco '" + banco + "' nao tem credencial cadastrada -- cadastre antes de ativar");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Falha ao alterar banco " + banco, e);
        }
    }

    private CredencialBancaria map(ResultSet rs) throws Exception {
        CredencialBancaria credencial = new CredencialBancaria();
        credencial.setBanco(rs.getString("banco"));
        credencial.setClientId(rs.getString("client_id"));
        credencial.setClientSecret(rs.getString("client_secret"));
        credencial.setCertPath(rs.getString("cert_path"));
        credencial.setCertPassword(rs.getString("cert_password"));
        credencial.setAppKey(rs.getString("app_key"));
        credencial.setBaseUrl(rs.getString("base_url"));
        credencial.setTokenUrl(rs.getString("token_url"));
        credencial.setConvenio(rs.getString("convenio"));
        credencial.setCarteira(rs.getString("carteira"));
        credencial.setVariacaoCarteira(rs.getString("variacao_carteira"));
        credencial.setWebhookAuthToken(rs.getString("webhook_auth_token"));
        credencial.setAtivo(rs.getBoolean("ativo"));
        Timestamp atualizadoEm = rs.getTimestamp("atualizado_em");
        credencial.setAtualizadoEm(atualizadoEm != null ? atualizadoEm.toInstant() : null);
        return credencial;
    }
}
