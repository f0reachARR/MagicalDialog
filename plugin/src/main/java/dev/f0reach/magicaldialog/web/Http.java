package dev.f0reach.magicaldialog.web;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 要求と応答の読み書き。 */
final class Http {
    private static final int MAX_BODY = 48 * 1024 * 1024;
    private static final Gson GSON = new Gson();

    private Http() {
    }

    static void requireMethod(final HttpExchange exchange, final String expected) throws HttpError {
        if (!exchange.getRequestMethod().equals(expected)) {
            throw new HttpError(405, "許可されていないメソッドです");
        }
    }

    static JsonObject body(final HttpExchange exchange) throws IOException, HttpError {
        final byte[] bytes = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
        if (bytes.length > MAX_BODY) {
            throw new HttpError(413, "データが大きすぎます（上限 48MB）");
        }
        final JsonObject body = GSON.fromJson(new String(bytes, StandardCharsets.UTF_8), JsonObject.class);
        if (body == null) {
            throw new HttpError(400, "本文がありません");
        }
        return body;
    }

    static void ok(final HttpExchange exchange) throws IOException {
        json(exchange, 200, new JsonObject());
    }

    static void json(final HttpExchange exchange, final int status, final JsonElement value) throws IOException {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        send(exchange, status, "application/json; charset=utf-8", GSON.toJson(value).getBytes(StandardCharsets.UTF_8));
    }

    /** すでに応答を始めていれば何もしない。 */
    static void error(final HttpExchange exchange, final int status, final String message) throws IOException {
        if (exchange.getResponseCode() != -1) {
            return;
        }
        final JsonObject out = new JsonObject();
        out.addProperty("error", message);
        json(exchange, status, out);
    }

    static void send(final HttpExchange exchange, final int status, final String type, final byte[] bytes)
        throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
        }
    }
}
