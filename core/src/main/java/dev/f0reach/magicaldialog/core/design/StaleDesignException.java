package dev.f0reach.magicaldialog.core.design;

/** 編集を始めた後に、別の人が同じダイアログを保存または削除していた。 */
public final class StaleDesignException extends Exception {
    public StaleDesignException() {
        super("編集中に、別の画面から同じダイアログが保存または削除されました");
    }
}
