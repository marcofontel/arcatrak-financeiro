package org.arcatrak.financeiro.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class AppConfig {

    private final Properties properties = new Properties();

    private AppConfig() {
    }

    /**
     * Le application.properties de um arquivo EXTERNO (./application.properties,
     * relativo ao diretorio de trabalho do processo) se ele existir --
     * assim da pra mudar configuracao em producao (porta, URL do
     * arcatrak-server, etc.) sem reempacotar o jar. Se nao existir arquivo
     * externo, cai no application.properties empacotado dentro do jar
     * (comportamento antigo, usado em dev/IntelliJ).
     */
    public static AppConfig load() {
        AppConfig config = new AppConfig();
        Path externo = Path.of("application.properties");
        if (Files.isRegularFile(externo)) {
            try (InputStream in = Files.newInputStream(externo)) {
                config.properties.load(in);
                return config;
            } catch (IOException e) {
                throw new RuntimeException("Falha ao carregar " + externo.toAbsolutePath(), e);
            }
        }
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                config.properties.load(in);
            }
        } catch (IOException e) {
            throw new RuntimeException("Falha ao carregar application.properties do classpath", e);
        }
        return config;
    }

    private String get(String key, String defaultValue) {
        return System.getProperty(key, properties.getProperty(key, defaultValue));
    }

    public int getPort() {
        return Integer.parseInt(get("server.port", "8081"));
    }

    public String getDatabaseUrl() {
        return get("database.url", "jdbc:h2:./data/arcatrak-financeiro;AUTO_SERVER=TRUE");
    }

    public String getDatabaseUser() {
        return get("database.user", "sa");
    }

    public String getDatabasePassword() {
        return get("database.password", "");
    }

    public String getArcatrakServerBaseUrl() {
        return get("arcatrak-server.baseUrl", "http://localhost:8082");
    }

    public String getArcatrakServerApiKey() {
        return get("arcatrak-server.apiKey", "");
    }

    // Credenciais bancarias (Itau/Bradesco/BB) NAO ficam mais aqui -- ver
    // CredencialBancariaResource e PaymentProviderFactory. Cadastro e feito
    // pelo frontend, gravado na tabela credencial_bancaria, nao em
    // application.properties (que exigiria reiniciar o servico a cada troca).
}
