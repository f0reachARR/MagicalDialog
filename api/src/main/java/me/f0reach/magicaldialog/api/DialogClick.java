package me.f0reach.magicaldialog.api;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A click on an element with the action "Send an event to plugins".
 *
 * <p>When the handler returns, the dialog is drawn again with fresh data. This does not happen if the handler
 * called {@link #close()} or {@link #open}, if an inventory was opened, or if the dialog has standard inputs,
 * which would lose what the player typed. Before showing a screen of another kind, call {@link #close()}.
 */
public interface DialogClick extends DialogView {
    /** The event name set in the design. */
    String action();

    /** Values of the standard inputs. Players choose them, so always check them. */
    Map<String, String> inputs();

    /**
     * Draws the dialog again, staying on the same page of each list. Use this after work that finishes later,
     * such as a database query. Can be called from any thread.
     * Does nothing if another dialog has been opened or is about to open, or if the dialog was closed by
     * {@link #close()}.
     *
     * <p>Java clients do not report that a player closed the dialog with Esc, so the dialog may reappear.
     */
    void refresh();

    /** Closes the dialog. Can be called from any thread. */
    void close();

    /**
     * Opens another dialog, which gets only these arguments. Can be called from any thread.
     * If it is this same dialog, it keeps the behavior that it was opened with.
     */
    CompletableFuture<OpenResult> open(String dialogId, Map<String, String> args);
}
