package me.f0reach.magicaldialog.api;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * What a dialog shows and does: its values, its lists and its click handlers. Immutable, so one object can
 * serve all players. All functions run on the player's thread.
 */
public final class DialogBehavior {
    private final Function<DialogView, Map<String, String>> args;
    private final Map<String, ItemList<?>> lists;
    private final Map<String, Consumer<DialogClick>> handlers;

    private DialogBehavior(final Builder builder) {
        this.args = builder.args;
        this.lists = Map.copyOf(builder.lists);
        this.handlers = Map.copyOf(builder.handlers);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Used by MagicalDialog. */
    public Map<String, String> args(final DialogView view) {
        return Map.copyOf(args.apply(view));
    }

    /** Used by MagicalDialog. */
    public Map<String, ItemList<?>> lists() {
        return lists;
    }

    /** Used by MagicalDialog. Returns null if there is no handler. */
    public Consumer<DialogClick> handler(final String action) {
        return handlers.get(action);
    }

    /** Collects the parts of a {@link DialogBehavior}. */
    public static final class Builder {
        private Function<DialogView, Map<String, String>> args = view -> Map.of();
        private final Map<String, ItemList<?>> lists = new HashMap<>();
        private final Map<String, Consumer<DialogClick>> handlers = new HashMap<>();

        private Builder() {
        }

        /**
         * Values for <code>{arg:name}</code>, in addition to the arguments that the dialog was opened with.
         * Computed each time the dialog is drawn, so it must not wait for a database or the network.
         */
        public Builder args(final Function<DialogView, Map<String, String>> values) {
            this.args = values;
            return this;
        }

        /** Fills the list with this name. */
        public Builder list(final String name, final ItemList<?> items) {
            lists.put(name, items);
            return this;
        }

        /**
         * Handles clicks on elements whose action is "Send an event to plugins".
         * In a list, a handler of the {@link ItemList} comes first.
         *
         * @param action the event name set in the design
         */
        public Builder on(final String action, final Consumer<DialogClick> handler) {
            handlers.put(action, handler);
            return this;
        }

        public DialogBehavior build() {
            return new DialogBehavior(this);
        }
    }
}
