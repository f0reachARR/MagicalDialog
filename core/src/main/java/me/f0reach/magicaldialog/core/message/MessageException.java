package me.f0reach.magicaldialog.core.message;

/** 利用者の言語で伝えられるエラー。 */
public abstract class MessageException extends Exception {
    private final transient Message text;

    protected MessageException(final Message text) {
        super(text.toString());
        this.text = text;
    }

    public final Message text() {
        return text;
    }
}
