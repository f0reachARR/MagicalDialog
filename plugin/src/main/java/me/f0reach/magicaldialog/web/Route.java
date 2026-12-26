package me.f0reach.magicaldialog.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;

@FunctionalInterface
interface Route {
    /** @param path 割り当てられた接頭辞を除いた残り */
    void handle(HttpExchange exchange, String path) throws IOException, HttpError, InvalidDesignException;
}
