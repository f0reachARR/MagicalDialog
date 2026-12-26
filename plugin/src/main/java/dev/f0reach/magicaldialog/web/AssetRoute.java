package dev.f0reach.magicaldialog.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.regex.Pattern;

/** jar に同梱したデザイナーの配信。 */
final class AssetRoute implements Route {
    private static final Pattern PATH = Pattern.compile("(?:assets/)?[A-Za-z0-9_-][A-Za-z0-9._-]*");
    private static final Map<String, String> TYPES = Map.of(
        "html", "text/html; charset=utf-8", "js", "text/javascript; charset=utf-8",
        "css", "text/css; charset=utf-8", "svg", "image/svg+xml", "png", "image/png",
        "woff2", "font/woff2", "woff", "font/woff");

    @Override
    public void handle(final HttpExchange exchange, final String requested) throws IOException, HttpError {
        Http.requireMethod(exchange, "GET");
        final String path = requested.isEmpty() ? "index.html" : requested;
        if (!PATH.matcher(path).matches()) {
            throw HttpError.notFound();
        }
        try (InputStream in = AssetRoute.class.getResourceAsStream("/web/" + path)) {
            if (in == null) {
                throw HttpError.notFound();
            }
            // ファイル名に内容のハッシュが付くのは assets/ 以下だけ
            exchange.getResponseHeaders().set("Cache-Control",
                path.startsWith("assets/") ? "public, max-age=31536000, immutable" : "no-cache");
            final String extension = path.substring(path.lastIndexOf('.') + 1);
            Http.send(exchange, 200, TYPES.getOrDefault(extension, "application/octet-stream"), in.readAllBytes());
        }
    }
}
