package org.arcatrak.financeiro;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.arcatrak.financeiro.config.AppConfig;
import org.arcatrak.financeiro.integration.ArcatrakServerClient;
import org.arcatrak.financeiro.repository.AsaasClienteRepository;
import org.arcatrak.financeiro.repository.AsaasWebhookEventoRepository;
import org.arcatrak.financeiro.repository.BoletoRepository;
import org.arcatrak.financeiro.repository.CobrancaRepository;
import org.arcatrak.financeiro.repository.ContratoRepository;
import org.arcatrak.financeiro.integration.gestor.GestorClient;
import org.arcatrak.financeiro.repository.CredencialBancariaRepository;
import org.arcatrak.financeiro.repository.Database;
import org.arcatrak.financeiro.repository.GestorChecagemAgendaRepository;
import org.arcatrak.financeiro.repository.GestorChecagemRepository;
import org.arcatrak.financeiro.repository.GestorConfigRepository;
import org.arcatrak.financeiro.repository.GestorLeituraContratosRepository;
import org.arcatrak.financeiro.repository.PagamentoRepository;

import javax.sql.DataSource;

public class AppModule extends AbstractModule {

    @Override
    protected void configure() {
        // PaymentProviderFactory nao precisa de bind() explicito -- tem um
        // unico construtor @Inject e o Guice resolve via JIT binding, desde
        // que CredencialBancariaRepository esteja disponivel (abaixo).
    }

    @Provides
    @Singleton
    AppConfig provideAppConfig() {
        return AppConfig.load();
    }

    @Provides
    @Singleton
    DataSource provideDataSource(AppConfig config) {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(config.getDatabaseUrl());
        hikariConfig.setUsername(config.getDatabaseUser());
        hikariConfig.setPassword(config.getDatabasePassword());
        HikariDataSource dataSource = new HikariDataSource(hikariConfig);
        Database.initSchema(dataSource);
        return dataSource;
    }

    @Provides
    @Singleton
    ContratoRepository provideContratoRepository(DataSource dataSource) {
        return new ContratoRepository(dataSource);
    }

    @Provides
    @Singleton
    CobrancaRepository provideCobrancaRepository(DataSource dataSource) {
        return new CobrancaRepository(dataSource);
    }

    @Provides
    @Singleton
    BoletoRepository provideBoletoRepository(DataSource dataSource) {
        return new BoletoRepository(dataSource);
    }

    @Provides
    @Singleton
    PagamentoRepository providePagamentoRepository(DataSource dataSource) {
        return new PagamentoRepository(dataSource);
    }

    @Provides
    @Singleton
    CredencialBancariaRepository provideCredencialBancariaRepository(DataSource dataSource) {
        return new CredencialBancariaRepository(dataSource);
    }

    @Provides
    @Singleton
    ArcatrakServerClient provideArcatrakServerClient(AppConfig config) {
        return new ArcatrakServerClient(config.getArcatrakServerBaseUrl(), config.getArcatrakServerApiKey());
    }

    @Provides
    @Singleton
    AsaasClienteRepository provideAsaasClienteRepository(DataSource dataSource) {
        return new AsaasClienteRepository(dataSource);
    }

    @Provides
    @Singleton
    AsaasWebhookEventoRepository provideAsaasWebhookEventoRepository(DataSource dataSource) {
        return new AsaasWebhookEventoRepository(dataSource);
    }

    @Provides
    @Singleton
    GestorConfigRepository provideGestorConfigRepository(DataSource dataSource) {
        return new GestorConfigRepository(dataSource);
    }

    @Provides
    @Singleton
    GestorChecagemRepository provideGestorChecagemRepository(DataSource dataSource) {
        return new GestorChecagemRepository(dataSource);
    }

    @Provides
    @Singleton
    GestorChecagemAgendaRepository provideGestorChecagemAgendaRepository(DataSource dataSource) {
        return new GestorChecagemAgendaRepository(dataSource);
    }

    @Provides
    @Singleton
    GestorLeituraContratosRepository provideGestorLeituraContratosRepository(DataSource dataSource) {
        return new GestorLeituraContratosRepository(dataSource);
    }

    @Provides
    @Singleton
    GestorClient provideGestorClient(GestorConfigRepository gestorConfigRepository,
                                     GestorLeituraContratosRepository leituraContratosRepository) {
        return new GestorClient(gestorConfigRepository, leituraContratosRepository);
    }
}
