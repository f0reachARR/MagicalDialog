package dev.f0reach.magicaldialog.web;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.f0reach.magicaldialog.DialogRegistry;
import dev.f0reach.magicaldialog.design.Design;
import dev.f0reach.magicaldialog.design.DesignValidator;
import dev.f0reach.magicaldialog.design.InvalidDesignException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.entity.Player;

/** デザイナーの配信、保存 API、リソースパックの配布。 */
public final class WebServer {
    private static final int MAX_BODY = 48 * 1024 * 1024;
    private static final Pattern ASSET = Pattern.compile("/(?:assets/)?[A-Za-z0-9_-][A-Za-z0-9._-]*");
    private static final Pattern HOST_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final Pattern IPV6 = Pattern.compile("\\[?([0-9A-Fa-f]*:[0-9A-Fa-f]*:[0-9A-Fa-f:.]*)");
    private static final String PNG_PREFIX = "data:image/png;base64,";
    private static final Map<String, String> TYPES = Map.of(
        "html", "text/html; charset=utf-8", "js", "text/javascript; charset=utf-8",
        "css", "text/css; charset=utf-8", "svg", "image/svg+xml", "png", "image/png",
        "woff2", "font/woff2", "woff", "font/woff");

    private final Gson gson = new Gson();
    private final DialogRegistry registry;
    private final TokenStore tokens;
    private final PlayerGateway players;
    private final Logger logger;
    private final String publicUrl;
    private final int port;
    private final boolean allowConsole;
    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    /** HTTP スレッドから Bukkit の API に触れないための窓口。 */
    public interface PlayerGateway {
        Iterable<String> names();

        boolean show(String player, String dialog);
    }

    public WebServer(
        final String bind, final int port, final String publicUrl, final boolean allowConsole,
        final DialogRegistry registry, final TokenStore tokens, final PlayerGateway players, final Logger logger
    ) throws IOException {
        this.registry = registry;
        this.tokens = tokens;
        this.players = players;
        this.logger = logger;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
        this.allowConsole = allowConsole;
        this.server = HttpServer.create(new InetSocketAddress(bind, port), 0);
        this.port = server.getAddress().getPort();
        server.setExecutor(executor);
        server.createContext("/", this::handle);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public int port() {
        return port;
    }

    /** @param player コンソールの場合は null */
    public String urlFor(final Player player) {
        if (!publicUrl.isEmpty()) {
            return publicUrl;
        }
        final InetSocketAddress address = player == null ? null : player.getVirtualHost();
        return "http://" + host(address == null ? "" : address.getHostString()) + ":" + port;
    }

    /**
     * 接続先ホスト名には、SRV 経由を示す末尾のドット、プロキシや Mod が足す \\0 以降の情報、
     * 26.4 の {@code ?_o=...} などが付く。先頭からホスト名として有効な部分だけを使う。
     */
    static String host(final String raw) {
        final Matcher ipv6 = IPV6.matcher(raw);
        if (ipv6.lookingAt()) {
            return "[" + ipv6.group(1) + "]";
        }
        final Matcher name = HOST_NAME.matcher(raw);
        return name.lookingAt() ? name.group().replaceAll("\\.+$", "") : "127.0.0.1";
    }

    private void handle(final HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
            final String path = exchange.getRequestURI().getPath();
            try {
                if (path.startsWith("/api/")) {
                    api(exchange, path.substring(5));
                } else if (path.startsWith("/pack/")) {
                    pack(exchange, path.substring(6));
                } else {
                    asset(exchange, path.equals("/") ? "/index.html" : path);
                }
            } catch (final HttpError e) {
                error(exchange, e.status, e.getMessage());
            } catch (final InvalidDesignException | JsonParseException | IllegalArgumentException
                           | IllegalStateException | ClassCastException e) {
                error(exchange, 400, e.getMessage() == null ? "リクエストが不正です" : e.getMessage());
            } catch (final NoSuchFileException e) {
                error(exchange, 404, "見つかりません");
            } catch (final IOException | RuntimeException e) {
                logger.log(Level.WARNING, exchange.getRequestMethod() + " " + path + " に失敗", e);
                error(exchange, 500, "サーバー内部のエラーです。ログを確認してください");
            }
        }
    }

    private void api(final HttpExchange exchange, final String path) throws IOException, InvalidDesignException, HttpError {
        final String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ") || !tokens.isValid(header.substring(7))) {
            throw new HttpError(401, "リンクの有効期限が切れています。/magicaldialog editor で発行し直してください");
        }
        final String method = exchange.getRequestMethod();
        final String[] parts = path.split("/");
        if (method.equals("GET") && path.equals("meta")) {
            final JsonObject meta = new JsonObject();
            meta.addProperty("consoleActions", allowConsole);
            final JsonArray names = new JsonArray();
            players.names().forEach(names::add);
            meta.add("players", names);
            json(exchange, 200, meta);
            return;
        }
        if (!parts[0].equals("dialogs") || parts.length > 3) {
            throw new HttpError(404, "見つかりません");
        }
        if (parts.length == 1) {
            requireMethod(method, "GET");
            list(exchange);
            return;
        }
        final String id = parts[1];
        if (!DesignValidator.ID.matcher(id).matches()) {
            throw new HttpError(400, "ID が不正です");
        }
        if (parts.length == 3) {
            if (!parts[2].equals("show")) {
                throw new HttpError(404, "見つかりません");
            }
            requireMethod(method, "POST");
            if (!players.show(body(exchange).get("player").getAsString(), id)) {
                throw new HttpError(404, "プレイヤーがオンラインではないか、ダイアログが保存されていません");
            }
            json(exchange, 200, new JsonObject());
            return;
        }
        switch (method) {
            case "GET" -> json(exchange, 200, registry.store().readRaw(id));
            case "PUT" -> {
                save(id, body(exchange));
                json(exchange, 200, new JsonObject());
            }
            case "DELETE" -> {
                registry.delete(id);
                json(exchange, 200, new JsonObject());
            }
            default -> throw new HttpError(405, "許可されていないメソッドです");
        }
    }

    private void list(final HttpExchange exchange) throws IOException {
        final Map<String, ?> loaded = registry.snapshot().dialogs();
        final JsonArray out = new JsonArray();
        for (final String id : registry.store().ids()) {
            final JsonObject item = new JsonObject();
            item.addProperty("id", id);
            item.addProperty("loaded", loaded.containsKey(id));
            item.addProperty("modified", registry.store().modified(id));
            final var compiled = registry.snapshot().dialogs().get(id);
            final Design design = compiled == null ? null : compiled.design();
            item.addProperty("title", design == null ? "" : design.title());
            out.add(item);
        }
        json(exchange, 200, out);
    }

    private void save(final String id, final JsonObject body) throws IOException, InvalidDesignException {
        final JsonObject design = body.getAsJsonObject("design");
        final JsonObject baked = body.getAsJsonObject("baked");
        if (design == null || baked == null) {
            throw new InvalidDesignException("design と baked が必要です");
        }
        final Map<String, byte[]> layers = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> entry : baked.entrySet()) {
            final String url = entry.getValue().getAsString();
            if (!url.startsWith(PNG_PREFIX)) {
                throw new InvalidDesignException("レイヤーは PNG の data URL です");
            }
            layers.put(entry.getKey(), Base64.getDecoder().decode(url.substring(PNG_PREFIX.length())));
        }
        registry.save(id, design, layers);
    }

    private void pack(final HttpExchange exchange, final String name) throws IOException, HttpError {
        final byte[] pack = name.endsWith(".zip") ? registry.pack(name.substring(0, name.length() - 4)) : null;
        if (pack == null) {
            throw new HttpError(404, "見つかりません");
        }
        send(exchange, 200, "application/zip", pack);
    }

    private void asset(final HttpExchange exchange, final String path) throws IOException, HttpError {
        requireMethod(exchange.getRequestMethod(), "GET");
        if (!ASSET.matcher(path).matches()) {
            throw new HttpError(404, "見つかりません");
        }
        try (InputStream in = WebServer.class.getResourceAsStream("/web" + path)) {
            if (in == null) {
                throw new HttpError(404, "見つかりません");
            }
            final String type = TYPES.get(path.substring(path.lastIndexOf('.') + 1));
            // ファイル名に内容のハッシュが付くのは assets/ 以下だけ
            exchange.getResponseHeaders().set("Cache-Control",
                path.startsWith("/assets/") ? "public, max-age=31536000, immutable" : "no-cache");
            send(exchange, 200, type == null ? "application/octet-stream" : type, in.readAllBytes());
        }
    }

    private JsonObject body(final HttpExchange exchange) throws IOException, HttpError {
        final byte[] bytes = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
        if (bytes.length > MAX_BODY) {
            throw new HttpError(413, "データが大きすぎます（上限 48MB）");
        }
        final JsonObject body = gson.fromJson(new String(bytes, StandardCharsets.UTF_8), JsonObject.class);
        if (body == null) {
            throw new HttpError(400, "本文がありません");
        }
        return body;
    }

    private static void requireMethod(final String actual, final String expected) throws HttpError {
        if (!actual.equals(expected)) {
            throw new HttpError(405, "許可されていないメソッドです");
        }
    }

    private void error(final HttpExchange exchange, final int status, final String message) throws IOException {
        if (exchange.getResponseCode() != -1) {
            return;
        }
        final JsonObject out = new JsonObject();
        out.addProperty("error", message);
        json(exchange, status, out);
    }

    private void json(final HttpExchange exchange, final int status, final JsonElement value) throws IOException {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        send(exchange, status, "application/json; charset=utf-8", gson.toJson(value).getBytes(StandardCharsets.UTF_8));
    }

    private static void send(final HttpExchange exchange, final int status, final String type, final byte[] bytes)
        throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
        }
    }

    private static final class HttpError extends Exception {
        private final int status;

        private HttpError(final int status, final String message) {
            super(message);
            this.status = status;
        }
    }
}
