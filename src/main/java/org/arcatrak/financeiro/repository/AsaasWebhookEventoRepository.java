package org.arcatrak.financeiro.repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;

/**
 * Controla idempotencia dos webhooks do Asaas -- a documentacao deles e
 * explicita que a entrega e "at least once" (o mesmo evento pode chegar mais
 * de uma vez). registrarSeNovo(id) devolve true na primeira vez que ve um
 * evento e false em qualquer repeticao, pra AsaasWebhookResource poder
 * ignorar duplicatas sem processar o pagamento duas vezes.
 */
public class AsaasWebhookEventoRepository {

    private final DataSource dataSource;

    public AsaasWebhookEventoRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public boolean registrarSeNovo(String eventoId) {
        if (jaRegistrado(eventoId)) {
            return false;
        }
        String sql = "INSERT INTO asaas_webhook_evento (id, recebido_em) VALUES (?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, eventoId);
            statement.setTimestamp(2, Timestamp.from(Instant.now()));
            statement.executeUpdate();
            return true;
        } catch (Exception e) {
            // Colisao de PK (o mesmo evento chegou quase ao mesmo tempo por
            // duas requisicoes concorrentes) -- trata como duplicata, nao erro.
            return false;
        }
    }

    private boolean jaRegistrado(String eventoId) {
        String sql = "SELECT 1 FROM asaas_webhook_evento WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, eventoId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao verificar evento de webhook " + eventoId, e);
        }
    }
}
