package dev.f0reach.magicaldialog.web;

/** そのまま利用者に返すエラー。 */
final class HttpError extends Exception {
    private final int status;

    HttpError(final int status, final String message) {
        super(message);
        this.status = status;
    }

    static HttpError notFound() {
        return new HttpError(404, "見つかりません");
    }

    int status() {
        return status;
    }
}
