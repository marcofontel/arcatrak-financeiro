package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.Boleto;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class BoletoRepository {

    private final DataSource dataSource;

    public BoletoRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long insert(Boleto boleto) {
        String sql = "INSERT INTO boleto (cobranca_id, provider, nosso_numero, linha_digitavel, status, "
                + "provider_id, pix_payload, pix_qr_code_base64) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, boleto.getCobrancaId());
            statement.setString(2, boleto.getProvider());
            statement.setString(3, boleto.getNossoNumero());
            statement.setString(4, boleto.getLinhaDigitavel());
            statement.setString(5, boleto.getStatus());
            statement.setString(6, boleto.getProviderId());
            statement.setString(7, boleto.getPixPayload());
            statement.setString(8, boleto.getPixQrCodeBase64());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao inserir boleto", e);
        }
    }

    public Boleto findByCobrancaId(long cobrancaId) {
        String sql = "SELECT * FROM boleto WHERE cobranca_id = ? ORDER BY id DESC LIMIT 1";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, cobrancaId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar boleto da cobranca " + cobrancaId, e);
        }
    }

    public Boleto findByProviderId(String providerId) {
        String sql = "SELECT * FROM boleto WHERE provider_id = ? ORDER BY id DESC LIMIT 1";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, providerId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar boleto pelo providerId " + providerId, e);
        }
    }

    private Boleto map(ResultSet rs) throws Exception {
        Boleto boleto = new Boleto();
        boleto.setId(rs.getLong("id"));
        boleto.setCobrancaId(rs.getLong("cobranca_id"));
        boleto.setProvider(rs.getString("provider"));
        boleto.setNossoNumero(rs.getString("nosso_numero"));
        boleto.setLinhaDigitavel(rs.getString("linha_digitavel"));
        boleto.setStatus(rs.getString("status"));
        boleto.setProviderId(rs.getString("provider_id"));
        boleto.setPixPayload(rs.getString("pix_payload"));
        boleto.setPixQrCodeBase64(rs.getString("pix_qr_code_base64"));
        return boleto;
    }
}
