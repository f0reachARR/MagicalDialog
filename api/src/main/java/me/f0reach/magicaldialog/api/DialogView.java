package me.f0reach.magicaldialog.api;

import java.util.Map;
import org.bukkit.entity.Player;

/** A dialog that is being shown to a player. */
public interface DialogView {
    Player player();

    String dialogId();

    /** The arguments that the dialog was opened with. */
    Map<String, String> args();
}
