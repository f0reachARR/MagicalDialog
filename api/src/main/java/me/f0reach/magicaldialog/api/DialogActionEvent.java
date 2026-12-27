package me.f0reach.magicaldialog.api;

import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Fired on the player's thread when an element with the action "Send an event to plugins" is clicked,
 * before the handlers of the {@link DialogBehavior}. Use it to watch dialogs that other plugins handle.
 */
public final class DialogActionEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final String dialogId;
    private final String action;
    private final Map<String, String> args;
    private final Map<String, String> inputs;

    public DialogActionEvent(
        final Player player, final String dialogId, final String action,
        final Map<String, String> args, final Map<String, String> inputs
    ) {
        super(player);
        this.dialogId = dialogId;
        this.action = action;
        this.args = Map.copyOf(args);
        this.inputs = Map.copyOf(inputs);
    }

    public String getDialogId() {
        return dialogId;
    }

    /** The event name set in the design. */
    public String getAction() {
        return action;
    }

    /** The arguments that the dialog was opened with. */
    public Map<String, String> getArgs() {
        return args;
    }

    /** Values of the standard inputs. Players choose them, so always check them. */
    public Map<String, String> getInputs() {
        return inputs;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
