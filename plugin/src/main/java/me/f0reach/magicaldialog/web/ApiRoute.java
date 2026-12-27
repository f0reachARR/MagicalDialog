package me.f0reach.magicaldialog.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import me.f0reach.magicaldialog.config.PluginConfig;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.design.StaleDesignException;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;

/**
 * デザイナーの API。すべてトークンが要る。
 *
 * <pre>
 * GET    meta
 * GET    dialogs
 * GET    dialogs/{id}
 * PUT    dialogs/{id}
 * DELETE dialogs/{id}
 * POST   dialogs/{id}/show
 * </pre>
 */
final class ApiRoute implements Route {
    private static final String BEARER = "Bearer ";
    private static final String VERSION = "Dialog-Version";
    private static final String PNG_PREFIX = "data:image/png;base64,";

    private final DialogLibrary library;
    private final TokenStore tokens;
    private final PlayerGateway players;
    private final PluginConfig config;

    ApiRoute(
        final DialogLibrary library, final TokenStore tokens, final PlayerGateway players, final PluginConfig config
    ) {
        this.library = library;
        this.tokens = tokens;
        this.players = players;
        this.config = config;
    }

    @Override
    public void handle(final HttpExchange exchange, final String path)
        throws IOException, HttpError, InvalidDesignException {
        authenticate(exchange);
        final String[] parts = path.split("/");
        if (path.equals("meta")) {
            Http.requireMethod(exchange, "GET");
            meta(exchange);
        } else if (path.equals("dialogs")) {
            Http.requireMethod(exchange, "GET");
            list(exchange);
        } else if (parts.length == 2 && parts[0].equals("dialogs")) {
            dialog(exchange, id(parts[1]));
        } else if (parts.length == 3 && parts[0].equals("dialogs") && parts[2].equals("show")) {
            Http.requireMethod(exchange, "POST");
            show(exchange, id(parts[1]));
        } else {
            throw HttpError.notFound();
        }
    }

    private void authenticate(final HttpExchange exchange) throws HttpError {
        final String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith(BEARER) || !tokens.isValid(header.substring(BEARER.length()))) {
            throw new HttpError(401, Text.LINK_EXPIRED.of());
        }
    }

    private static String id(final String raw) throws HttpError {
        if (!DesignValidator.ID.matcher(raw).matches()) {
            throw new HttpError(400, Text.BAD_REQUEST_ID.of());
        }
        return raw;
    }

    private void meta(final HttpExchange exchange) throws IOException {
        final JsonArray names = new JsonArray();
        players.names().forEach(names::add);
        final JsonObject meta = new JsonObject();
        meta.addProperty("consoleActions", config.consoleActions());
        meta.addProperty("hoverEffects", config.hoverEffects());
        meta.addProperty("bedrock", config.bedrock());
        meta.add("players", names);
        final JsonArray sets = new JsonArray();
        library.pictureSets().forEach(sets::add);
        meta.add("pictureSets", sets);
        Http.json(exchange, 200, meta);
    }

    private void list(final HttpExchange exchange) throws IOException {
        final Map<String, CompiledDialog> loaded = library.snapshot().dialogs();
        final JsonArray out = new JsonArray();
        for (final String id : library.ids()) {
            final CompiledDialog dialog = loaded.get(id);
            final JsonObject item = new JsonObject();
            item.addProperty("id", id);
            item.addProperty("loaded", dialog != null);
            item.addProperty("modified", library.modified(id));
            item.addProperty("provided", library.isProvided(id));
            item.addProperty("title", dialog == null ? "" : dialog.design().title());
            out.add(item);
        }
        Http.json(exchange, 200, out);
    }

    private void dialog(final HttpExchange exchange, final String id)
        throws IOException, HttpError, InvalidDesignException {
        switch (exchange.getRequestMethod()) {
            case "GET" -> {
                final DialogLibrary.Stored stored = library.read(id);
                exchange.getResponseHeaders().set(VERSION, stored.version());
                Http.json(exchange, 200, stored.raw());
            }
            case "PUT" -> {
                final String expected = exchange.getRequestHeaders().getFirst(VERSION);
                final JsonObject saved = new JsonObject();
                saved.addProperty("version",
                    save(id, Http.body(exchange), expected == null ? DialogLibrary.ANY_VERSION : expected));
                Http.json(exchange, 200, saved);
            }
            case "DELETE" -> {
                library.delete(id);
                Http.ok(exchange);
            }
            default -> throw new HttpError(405, Text.METHOD_NOT_ALLOWED.of());
        }
    }

    private String save(final String id, final JsonObject body, final String expected)
        throws IOException, HttpError, InvalidDesignException {
        final JsonObject design = body.getAsJsonObject("design");
        final JsonObject baked = body.getAsJsonObject("baked");
        if (design == null || baked == null) {
            throw new InvalidDesignException(Text.MISSING_FIELDS.of());
        }
        final Map<String, byte[]> layers = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> entry : baked.entrySet()) {
            final String url = entry.getValue().getAsString();
            if (!url.startsWith(PNG_PREFIX)) {
                throw new InvalidDesignException(Text.NOT_PNG.of());
            }
            layers.put(entry.getKey(), Base64.getDecoder().decode(url.substring(PNG_PREFIX.length())));
        }
        try {
            return library.save(id, design, layers, expected);
        } catch (final StaleDesignException e) {
            throw new HttpError(409, e.text());
        }
    }

    private void show(final HttpExchange exchange, final String id) throws IOException, HttpError {
        if (!players.show(Http.body(exchange).get("player").getAsString(), id)) {
            throw new HttpError(404, Text.CANNOT_SHOW.of());
        }
        Http.ok(exchange);
    }
}
