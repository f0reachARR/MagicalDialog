package me.f0reach.magicaldialog.core.design;

import me.f0reach.magicaldialog.core.message.MessageException;
import me.f0reach.magicaldialog.core.message.Text;

/** 編集を始めた後に、別の人が同じダイアログを保存または削除していた。 */
public final class StaleDesignException extends MessageException {
    public StaleDesignException() {
        super(Text.STALE_DESIGN.of());
    }
}
