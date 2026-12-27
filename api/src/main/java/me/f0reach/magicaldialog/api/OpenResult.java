package me.f0reach.magicaldialog.api;

/** What happened to a request to open a dialog. More values may be added. */
public enum OpenResult {
    /** The dialog was sent to the player. */
    SHOWN,
    /** There is no such dialog, or it contains an error. Errors are written to the server log. */
    NOT_FOUND,
    /** The player declined the resource pack. They have been told why nothing opened. */
    PACK_DECLINED,
    /** The player's client could not load the resource pack. They have been told why nothing opened. */
    PACK_FAILED,
    /** Another dialog was opened while this one was waiting for the resource pack. */
    REPLACED,
    /** The player left. */
    LEFT,
    /** Something threw an exception, such as the {@link DialogBehavior}. It was written to the server log. */
    FAILED
}
