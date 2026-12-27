package me.f0reach.magicaldialog.api;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The items of one list in a dialog. The cells of the current page are filled in order, and the rest are hidden.
 *
 * @param <T> type of the items
 */
public final class ItemList<T> {
    private final Function<DialogView, ? extends List<? extends T>> items;
    private final Function<? super T, Map<String, String>> values;
    private final Map<String, BiConsumer<DialogClick, ? super T>> handlers;

    private ItemList(
        final Function<DialogView, ? extends List<? extends T>> items,
        final Function<? super T, Map<String, String>> values,
        final Map<String, BiConsumer<DialogClick, ? super T>> handlers
    ) {
        this.items = Objects.requireNonNull(items);
        this.values = Objects.requireNonNull(values);
        this.handlers = Map.copyOf(handlers);
    }

    /**
     * Both functions run on the player's thread each time the dialog is drawn, so they must not wait for
     * a database or the network.
     *
     * @param items  all items, over all pages. They may depend on the player and the arguments
     * @param values values for <code>{item:name}</code>. Only called for the items of the current page
     */
    public static <T> ItemList<T> of(
        final Function<DialogView, ? extends List<? extends T>> items,
        final Function<? super T, Map<String, String>> values
    ) {
        return new ItemList<>(items, values, Map.of());
    }

    /**
     * Handles clicks on elements in the cells.
     *
     * @param action  the event name set in the design
     * @param handler gets the item that the player saw in the cell, even if the items have changed since
     */
    public ItemList<T> on(final String action, final BiConsumer<DialogClick, ? super T> handler) {
        final Map<String, BiConsumer<DialogClick, ? super T>> all = new HashMap<>(handlers);
        all.put(action, handler);
        return new ItemList<>(items, values, all);
    }

    /** Used by MagicalDialog. */
    public List<T> items(final DialogView view) {
        return List.copyOf(items.apply(view));
    }

    /** Used by MagicalDialog. */
    public Map<String, String> values(final T item) {
        return Map.copyOf(values.apply(item));
    }

    /** Used by MagicalDialog. Returns null if there is no handler. */
    public BiConsumer<DialogClick, ? super T> handler(final String action) {
        return handlers.get(action);
    }
}
