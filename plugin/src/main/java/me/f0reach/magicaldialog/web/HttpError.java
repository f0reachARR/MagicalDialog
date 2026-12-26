package me.f0reach.magicaldialog.web;

import me.f0reach.magicaldialog.core.message.Message;
import me.f0reach.magicaldialog.core.message.MessageException;
import me.f0reach.magicaldialog.core.message.Text;

/** そのまま利用者に返すエラー。 */
final class HttpError extends MessageException {
    private final int status;

    HttpError(final int status, final Message message) {
        super(message);
        this.status = status;
    }

    static HttpError notFound() {
        return new HttpError(404, Text.NOT_FOUND.of());
    }

    int status() {
        return status;
    }
}
