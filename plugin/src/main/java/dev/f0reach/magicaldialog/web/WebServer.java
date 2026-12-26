package dev.f0reach.magicaldialog.web;

import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.f0reach.magicaldialog.config.PluginConfig;
import dev.f0reach.magicaldialog.core.DialogLibrary;
import dev.f0reach.magicaldialog.core.design.InvalidDesignException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.NoSuchFileException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/** 内蔵 HTTP サーバー。経路の割り当てとエラー処理を受け持つ。 */
public final class WebServer {
    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Logger logger;

    public WebServer(
        final PluginConfig config, final DialogLibrary library, final TokenStore tokens,
        final PlayerGateway players, final Logger logger
    ) throws IOException {
        this.logger = logger;
        this.server = HttpServer.create(new InetSocketAddress(config.web().bind(), config.web().port()), 0);
        server.setExecutor(executor);
        mount("/", new AssetRoute());
        mount("/pack/", new PackRoute(library));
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
            Http.error(exchange, e.status(), e.getMessage());
        } catch (final InvalidDesignException | JsonParseException | IllegalArgumentException
                       | IllegalStateException | ClassCastException e) {
            Http.error(exchange, 400, e.getMessage() == null ? "リクエストが不正です" : e.getMessage());
        } catch (final NoSuchFileException e) {
            Http.error(exchange, 404, "見つかりません");
        } catch (final IOException | RuntimeException e) {
            logger.log(Level.WARNING, exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath()
                + " に失敗", e);
            Http.error(exchange, 500, "サーバー内部のエラーです。ログを確認してください");
        }
    }
}
