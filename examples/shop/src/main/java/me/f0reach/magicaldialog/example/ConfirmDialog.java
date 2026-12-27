package me.f0reach.magicaldialog.example;

import me.f0reach.magicaldialog.api.DialogDesign;
import org.bukkit.plugin.Plugin;

/** A dialog that was saved by the designer, or built by the AI skill, and copied into the jar. */
final class ConfirmDialog {
    static final String ID = "demo-confirm";

    private ConfirmDialog() {
    }

    static DialogDesign design(final Plugin plugin) {
        return DialogDesign.fromResources(plugin, "dialogs/" + ID);
    }
}
