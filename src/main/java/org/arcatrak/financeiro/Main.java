package org.arcatrak.financeiro;


import com.google.inject.Guice;
import com.google.inject.Injector;
import org.arcatrak.financeiro.api.JerseyConfig;
import org.arcatrak.financeiro.checagem.GestorChecagemAgendador;
import org.arcatrak.financeiro.config.AppConfig;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.glassfish.jersey.servlet.ServletContainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Main {

    private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Injector injector = Guice.createInjector(new AppModule());

        JerseyConfig jerseyConfig = injector.getInstance(JerseyConfig.class);
        int port = injector.getInstance(AppConfig.class).getPort();

        Server server = new Server(port);
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");
        server.setHandler(context);

        ServletHolder jerseyServlet = new ServletHolder(new ServletContainer(jerseyConfig));
        context.addServlet(jerseyServlet, "/api/*");

        server.start();
        injector.getInstance(GestorChecagemAgendador.class).iniciar();
        LOGGER.info("arcatrak-financeiro rodando em http://localhost:{}", port);
        server.join();
    }
}
