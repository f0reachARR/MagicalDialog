package me.f0reach.magicaldialog.core.design;

import me.f0reach.magicaldialog.core.message.Message;
import me.f0reach.magicaldialog.core.message.MessageException;

public final class InvalidDesignException extends MessageException {
    public InvalidDesignException(final Message message) {
        super(message);
    }
}
