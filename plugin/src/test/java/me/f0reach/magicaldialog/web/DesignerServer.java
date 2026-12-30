package me.f0reach.magicaldialog.web;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.logging.Logger;
import me.f0reach.magicaldialog.config.PluginConfig;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.design.DesignStore;
import net.kyori.adventure.text.Component;

/**
 * Minecraft なしでデザイナーと API を動かす。E2E テスト用で、保存先は毎回空の一時ディレクトリになる。
 *
 * <p>次のポートの {@code /token} は、{@code /magicaldialog editor} の代わりにトークンを発行する。
 */
public final class DesignerServer {
    private DesignerServer() {
    }

    public static void main(final String[] args) throws IOException {
        final int port = Integer.parseInt(args[0]);
        final Logger logger = Logger.getLogger("DesignerServer");
        final PluginConfig config = new PluginConfig(
            new PluginConfig.Web(true, "127.0.0.1", port, "", Duration.ofHours(12)),
            new PluginConfig.Pack(PluginConfig.Delivery.BUILT_IN, "", true, false, Component.empty()), false, true, true);
        final DialogLibrary library = new DialogLibrary(
            new DesignStore(Files.createTempDirectory("magicaldialog-")), false, true, true, logger);
        library.reload();
        final TokenStore tokens = new TokenStore(config.web().tokenLifetime());
        new WebServer(config, library, tokens, new PlayerGateway() {
            @Override
            public Iterable<String> names() {
                return List.of("Steve");
            }

            @Override
            public boolean show(final String player, final String dialog) {
                return library.snapshot().dialogs().containsKey(dialog);
            }
        }, new HostedImages(), logger).start();

        final HttpServer control = HttpServer.create(new InetSocketAddress("127.0.0.1", port + 1), 0);
        control.createContext("/token", exchange -> {
            try (exchange) {
                Http.send(exchange, 200, "text/plain", tokens.issue().getBytes(StandardCharsets.UTF_8));
            }
        });
        control.start();
    }
}
