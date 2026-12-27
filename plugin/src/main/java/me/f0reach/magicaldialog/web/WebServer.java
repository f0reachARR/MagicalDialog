package me.f0reach.magicaldialog.web;

import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.NoSuchFileException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import me.f0reach.magicaldialog.config.PluginConfig;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.message.Text;

/** 内蔵 HTTP サーバー。経路の割り当てとエラー処理を受け持つ。 */
public final class WebServer {
    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Logger logger;

    public WebServer(
        final PluginConfig config, final DialogLibrary library, final TokenStore tokens,
        final PlayerGateway players, final HostedImages images, final Logger logger
    ) throws IOException {
        this.logger = logger;
        this.server = HttpServer.create(new InetSocketAddress(config.web().bind(), config.web().port()), 0);
        server.setExecutor(executor);
        mount("/", new AssetRoute());
        mount("/pack/", new PackRoute(library));
        mount(ImageRoute.PREFIX, new ImageRoute(images));
        mount("/api/", new ApiRoute(library, tokens, players, config));
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    private void mount(final String prefix, final Route route) {
        server.createContext(prefix, exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
                exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
                dispatch(exchange, route, exchange.getRequestURI().getPath().substring(prefix.length()));
            }
        });
    }

    private void dispatch(final HttpExchange exchange, final Route route, final String path) throws IOException {
        try {
            route.handle(exchange, path);
        } catch (final HttpError e) {
            Http.error(exchange, e.status(), e.text());
        } catch (final InvalidDesignException e) {
            Http.error(exchange, 400, e.text());
        } catch (final JsonParseException | IllegalArgumentException
                       | IllegalStateException | ClassCastException e) {
            Http.error(exchange, 400, Text.BAD_REQUEST.of(e.getMessage()));
        } catch (final NoSuchFileException e) {
            Http.error(exchange, 404, Text.NOT_FOUND.of());
        } catch (final IOException | RuntimeException e) {
            logger.log(Level.WARNING, Text.REQUEST_FAILED.of(
                exchange.getRequestMethod(), exchange.getRequestURI().getPath()).toString(), e);
            Http.error(exchange, 500, Text.INTERNAL_ERROR.of());
        }
    }
}
