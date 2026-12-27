package me.f0reach.magicaldialog.api;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Entry point for other plugins.
 *
 * <p>Everything registered here is removed when the owning plugin is disabled. Register in {@code onEnable}:
 * all dialogs go into one resource pack, and what is registered while the server starts is built only once.
 * Registering later works too, but players download the pack again, and Bedrock players see the change after
 * they rejoin. Prices, names and stock belong in {@link DialogBehavior}, which never changes the pack.
 *
 * <p>All methods can be called from any thread.
 */
public interface MagicalDialog {
    /** @throws IllegalStateException if MagicalDialog is not enabled */
    static MagicalDialog get() {
        final MagicalDialog api = Bukkit.getServicesManager().load(MagicalDialog.class);
        if (api == null) {
            throw new IllegalStateException("MagicalDialog is not enabled");
        }
        return api;
    }

    /**
     * Adds a dialog, or replaces one that the same plugin registered.
     * If the server owner saves a dialog with the same ID in the designer, theirs is used instead.
     *
     * <p>What is registered while the server starts can be opened as soon as players join. After that, building
     * the pack takes a moment, so wait for the result before you open the dialog.
     *
     * @return completed when the dialog can be opened, possibly on another thread. It completes exceptionally
     *         if the pack could not be built
     * @throws IllegalArgumentException if the design contains an error, or another plugin has registered a dialog
     *         with this ID
     */
    CompletableFuture<Void> register(Plugin owner, DialogDesign design);

    /**
     * Adds a set of images for "picture" elements, or replaces one that the same plugin registered.
     * Images keep their proportions and are fitted into the element.
     *
     * <p>One dialog can hold about 70,000 different images. An image counts once for each size of element and
     * each row of a list that it can appear in.
     *
     * @param set  name of the set, using letters, digits, {@code _} and {@code -}
     * @param pngs PNG files by the name that the element refers to
     * @return completed when the images can be shown, as for {@link #register}
     * @throws IllegalArgumentException if a file is not a readable PNG, or another plugin has registered this set
     */
    CompletableFuture<Void> registerImages(Plugin owner, String set, Map<String, byte[]> pngs);

    /**
     * Sets the data and the click handlers of a dialog, however it is opened: by a command, by another dialog
     * or by {@link #open(Player, String, Map)}.
     *
     * @throws IllegalArgumentException if another plugin has bound this dialog
     */
    void bind(Plugin owner, String dialogId, DialogBehavior behavior);

    /** Opens a dialog without arguments. */
    default CompletableFuture<OpenResult> open(final Player player, final String dialogId) {
        return open(player, dialogId, Map.of());
    }

    /**
     * Opens a dialog.
     *
     * @param args values for <code>{arg:name}</code>. To start on a later page of the list {@code item},
     *             pass {@code page-item}. It is used once, and is not part of {@link DialogView#args()}
     * @return completed when the dialog has been sent, or could not be. It never completes exceptionally.
     *         It may complete on any thread that can access the player
     */
    CompletableFuture<OpenResult> open(Player player, String dialogId, Map<String, String> args);

    /** Opens a dialog with a behavior for this time only, instead of the bound one. */
    CompletableFuture<OpenResult> open(
        Plugin owner, Player player, String dialogId, Map<String, String> args, DialogBehavior behavior);
}
