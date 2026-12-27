package me.f0reach.magicaldialog.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;

/** 統合版のフォームに出す画像を配る。 */
final class ImageRoute implements Route {
    static final String PREFIX = "/image/";
    static final String SUFFIX = ".png";

    private final HostedImages images;

    ImageRoute(final HostedImages images) {
        this.images = images;
    }

    @Override
    public void handle(final HttpExchange exchange, final String name) throws IOException, HttpError {
        final byte[] png = name.endsWith(SUFFIX) ? images.get(name.substring(0, name.length() - SUFFIX.length())) : null;
        if (png == null) {
            throw HttpError.notFound();
        }
        Http.send(exchange, 200, "image/png", png);
    }
}
