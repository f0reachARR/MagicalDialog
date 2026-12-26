package dev.f0reach.magicaldialog.web;

import com.sun.net.httpserver.HttpExchange;
import dev.f0reach.magicaldialog.core.DialogLibrary;
import java.io.IOException;

/** {@code <SHA-1>.zip} の形で、リソースパックを配布する。 */
final class PackRoute implements Route {
    private static final String SUFFIX = ".zip";

    private final DialogLibrary library;

    PackRoute(final DialogLibrary library) {
        this.library = library;
    }

    @Override
    public void handle(final HttpExchange exchange, final String name) throws IOException, HttpError {
        final byte[] pack = name.endsWith(SUFFIX)
            ? library.pack(name.substring(0, name.length() - SUFFIX.length()))
            : null;
        if (pack == null) {
            throw HttpError.notFound();
        }
        Http.send(exchange, 200, "application/zip", pack);
    }
}
