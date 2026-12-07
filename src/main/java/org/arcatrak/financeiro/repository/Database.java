package org.arcatrak.financeiro.repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public final class Database {

    private Database() {
    }

    public static void initSchema(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("""
                CREATE TABLE IF NOT EXISTS contrato (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    cliente_id VARCHAR(64) NOT NULL,
                    veiculo_id VARCHAR(64) NOT NULL,
                    empresa_id VARCHAR(64) NOT NULL,
                    valor DECIMAL(12,2) NOT NULL,
                    dia_vencimento INT NOT NULL,
                    vigencia_inicio DATE NOT NULL,
                    vigencia_fim DATE,
                    status VARCHAR(32) NOT NULL,
                    banco VARCHAR(16) NOT NULL DEFAULT 'manual'
                )
                """);

            statement.execute("""
                CREATE TABLE IF NOT EXISTS cobranca (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    contrato_id BIGINT NOT NULL REFERENCES contrato(id),
                    competencia VARCHAR(7) NOT NULL,
                    valor DECIMAL(12,2) NOT NULL,
                    vencimento DATE NOT NULL,
                    status VARCHAR(32) NOT NULL
                )
                """);

            statement.execute("""
                CREATE TABLE IF NOT EXISTS boleto (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    cobranca_id BIGINT NOT NULL REFERENCES cobranca(id),
                    provider VARCHAR(32) NOT NULL,
                    nosso_numero VARCHAR(64) NOT NULL,
                    linha_digitavel VARCHAR(64),
                    status VARCHAR(32) NOT NULL
                )
                """);

            // provider_id/pix_* nao existiam na tabela original (Fase 1, so
            // ManualPaymentProvider) -- adicionadas em Fase 2 pra guardar o id
            // da cobranca no PSP (usado pelo webhook pra achar o boleto local
            // e pelo pagamento por cartao) e os dados do QR code Pix. Coluna
            // nova em tabela que ja existe em producao -- CREATE TABLE IF NOT
            // EXISTS acima nao cobre isso, precisa de ALTER explicito.
            adicionarColunaSeNaoExistir(connection, "boleto", "provider_id", "VARCHAR(128)");
            adicionarColunaSeNaoExistir(connection, "boleto", "pix_payload", "TEXT");
            adicionarColunaSeNaoExistir(connection, "boleto", "pix_qr_code_base64", "TEXT");

            statement.execute("""
                CREATE TABLE IF NOT EXISTS pagamento (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    cobranca_id BIGINT NOT NULL REFERENCES cobranca(id),
                    valor_pago DECIMAL(12,2) NOT NULL,
                    data_pagamento DATE NOT NULL,
                    forma VARCHAR(32) NOT NULL
                )
                """);

            statement.execute("""
                CREATE TABLE IF NOT EXISTS credencial_bancaria (
                    banco VARCHAR(16) PRIMARY KEY,
                    client_id VARCHAR(256),
                    client_secret VARCHAR(512),
                    cert_path VARCHAR(512),
                    cert_password VARCHAR(256),
                    app_key VARCHAR(256),
                    base_url VARCHAR(256),
                    token_url VARCHAR(256),
                    convenio VARCHAR(64),
                    carteira VARCHAR(16),
                    variacao_carteira VARCHAR(16),
                    ativo BOOLEAN NOT NULL DEFAULT FALSE,
                    atualizado_em TIMESTAMP
                )
                """);

            // webhook_auth_token: token que o Asaas devolve em cada chamada de
            // webhook (header asaas-access-token), configurado por nos na hora
            // de criar o webhook no Asaas -- ver AsaasWebhookResource. Mesmo
            // tratamento de "nunca em texto claro na resposta" que client_secret.
            adicionarColunaSeNaoExistir(connection, "credencial_bancaria", "webhook_auth_token", "VARCHAR(512)");

            statement.execute("""
                CREATE TABLE IF NOT EXISTS asaas_cliente (
                    cliente_id VARCHAR(64) PRIMARY KEY,
                    asaas_customer_id VARCHAR(64) NOT NULL,
                    criado_em TIMESTAMP
                )
                """);

            // Idempotencia dos webhooks do Asaas (modelo "at least once" -- o
            // mesmo evento pode chegar mais de uma vez): guarda o id de cada
            // evento ja processado, PK evita processar duas vezes.
            statement.execute("""
                CREATE TABLE IF NOT EXISTS asaas_webhook_evento (
                    id VARCHAR(64) PRIMARY KEY,
                    recebido_em TIMESTAMP
                )
                """);

            // Gestor (WebDataSoft) -- fonte de consulta ALTERNATIVA e somente
            // leitura pra clientes especificos cujo contrato/parcelas vivem
            // la, nao aqui (ver org.arcatrak.financeiro.gestor). Linha unica
            // (id sempre 1) com a chave da API e o slug da empresa no Gestor
            // -- cadastrado pelo frontend, igual credencial_bancaria, sem
            // precisar reiniciar o servico.
            statement.execute("""
                CREATE TABLE IF NOT EXISTS gestor_config (
                    id INT PRIMARY KEY,
                    empresa_slug VARCHAR(128),
                    api_key VARCHAR(255),
                    atualizado_em TIMESTAMP
                )
                """);

            // Checagem em lote do Gestor (ver GestorChecagemService): agenda
            // da checagem automatica (uma linha por empresa; '' = todas),
            // cada checagem rodada e as linhas do resultado de cada uma.
            // TIMESTAMP NULL explicito: sem ele o MySQL pode preencher/
            // atualizar sozinho a primeira coluna TIMESTAMP da tabela.
            statement.execute("""
                CREATE TABLE IF NOT EXISTS gestor_checagem_agenda (
                    empresa_id VARCHAR(64) PRIMARY KEY,
                    ativo BOOLEAN NOT NULL DEFAULT FALSE,
                    horario VARCHAR(5) NOT NULL,
                    dias_atraso INT NOT NULL,
                    ultima_execucao DATE NULL,
                    atualizado_por VARCHAR(128),
                    atualizado_em TIMESTAMP NULL
                )
                """);

            statement.execute("""
                CREATE TABLE IF NOT EXISTS gestor_checagem (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    origem VARCHAR(16) NOT NULL,
                    status VARCHAR(16) NOT NULL,
                    empresa_id VARCHAR(64) NOT NULL,
                    usuario VARCHAR(128),
                    dias_atraso INT NOT NULL,
                    total_clientes INT NOT NULL DEFAULT 0,
                    consultados INT NOT NULL DEFAULT 0,
                    chamadas_gestor INT NOT NULL DEFAULT 0,
                    qtd_inadimplente INT NOT NULL DEFAULT 0,
                    qtd_em_dia INT NOT NULL DEFAULT 0,
                    qtd_ja_bloqueado INT NOT NULL DEFAULT 0,
                    qtd_bloqueado_em_dia INT NOT NULL DEFAULT 0,
                    qtd_revisar INT NOT NULL DEFAULT 0,
                    qtd_sem_contrato INT NOT NULL DEFAULT 0,
                    qtd_erro INT NOT NULL DEFAULT 0,
                    iniciada_em TIMESTAMP NULL,
                    terminada_em TIMESTAMP NULL,
                    mensagem VARCHAR(1000)
                )
                """);

            statement.execute("""
                CREATE TABLE IF NOT EXISTS gestor_checagem_item (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    checagem_id BIGINT NOT NULL,
                    cliente_uid VARCHAR(64),
                    cliente_nome VARCHAR(255),
                    documento VARCHAR(32),
                    veiculo_uid VARCHAR(64),
                    veiculo_placa VARCHAR(32),
                    placa_gestor VARCHAR(32),
                    contratos VARCHAR(500),
                    situacao VARCHAR(32) NOT NULL,
                    parcelas_vencidas INT NOT NULL DEFAULT 0,
                    maior_atraso INT NOT NULL DEFAULT 0,
                    valor_vencido DECIMAL(12,2) NOT NULL DEFAULT 0,
                    observacao VARCHAR(500),
                    acao VARCHAR(16),
                    acao_usuario VARCHAR(128),
                    acao_em TIMESTAMP NULL
                )
                """);
            criarIndiceSeNaoExistir(connection, "gestor_checagem_item",
                    "idx_gestor_checagem_item_checagem", "checagem_id");

            // Ultima leitura dos contratos de cada cliente no Gestor (ver
            // GestorLeituraContratosRepository): uma linha por CPF/CNPJ.
            statement.execute("""
                CREATE TABLE IF NOT EXISTS gestor_leitura_contratos (
                    documento VARCHAR(32) PRIMARY KEY,
                    contratos_json MEDIUMTEXT NOT NULL,
                    lido_em TIMESTAMP NULL
                )
                """);

            garantirBancoManualCadastrado(connection);

        } catch (Exception e) {
            throw new RuntimeException("Falha ao inicializar schema", e);
        }
    }

    /**
     * O provider "manual" (Fase 1, ManualPaymentProvider) nao tem nenhuma
     * credencial de verdade -- nao faz sentido exigir que alguem "cadastre"
     * ele pelo frontend antes de poder usa-lo. Garante que a linha exista
     * desde o primeiro boot, sempre ativa (nunca sobrescreve um estado
     * existente -- so insere se ainda nao existir).
     */
    private static void garantirBancoManualCadastrado(Connection connection) throws Exception {
        try (PreparedStatement existe = connection.prepareStatement(
                "SELECT 1 FROM credencial_bancaria WHERE banco = 'manual'");
             ResultSet rs = existe.executeQuery()) {
            if (rs.next()) {
                return;
            }
        }
        try (PreparedStatement inserir = connection.prepareStatement(
                "INSERT INTO credencial_bancaria (banco, ativo, atualizado_em) VALUES ('manual', TRUE, CURRENT_TIMESTAMP)")) {
            inserir.executeUpdate();
        }
    }

    /**
     * Adiciona uma coluna numa tabela que ja pode existir em producao sem
     * ela (CREATE TABLE IF NOT EXISTS nao altera tabela existente). Usa
     * DatabaseMetaData.getColumns (JDBC padrao, funciona igual em H2 e
     * MySQL) em vez de information_schema direto, pra nao depender de
     * regras de maiusculas/minusculas especificas de cada dialeto.
     */
    private static void adicionarColunaSeNaoExistir(
            Connection connection, String tabela, String coluna, String definicaoTipo) throws Exception {
        if (colunaExiste(connection, tabela, coluna)) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + tabela + " ADD COLUMN " + coluna + " " + definicaoTipo);
        }
    }

    /**
     * CREATE INDEX IF NOT EXISTS nao existe no MySQL -- confere pelo
     * DatabaseMetaData (H2 guarda o nome da tabela em maiusculo, MySQL em
     * minusculo, por isso tenta os dois).
     */
    private static void criarIndiceSeNaoExistir(
            Connection connection, String tabela, String indice, String colunas) throws Exception {
        for (String nome : new String[] {tabela, tabela.toUpperCase()}) {
            try (ResultSet rs = connection.getMetaData().getIndexInfo(null, null, nome, false, true)) {
                while (rs.next()) {
                    if (indice.equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                        return;
                    }
                }
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE INDEX " + indice + " ON " + tabela + " (" + colunas + ")");
        }
    }

    private static boolean colunaExiste(Connection connection, String tabela, String coluna) throws Exception {
        try (ResultSet rs = connection.getMetaData().getColumns(null, null, "%", null)) {
            while (rs.next()) {
                if (tabela.equalsIgnoreCase(rs.getString("TABLE_NAME"))
                        && coluna.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }
}
