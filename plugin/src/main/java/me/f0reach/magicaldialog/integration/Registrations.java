package me.f0reach.magicaldialog.integration;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import me.f0reach.magicaldialog.api.DialogBehavior;
import me.f0reach.magicaldialog.api.DialogDesign;
import me.f0reach.magicaldialog.core.DialogLibrary;
import org.bukkit.plugin.Plugin;

/** 他のプラグインが渡したものを、持ち主と一緒に覚える。 */
public final class Registrations {
    private record Owned<T>(Plugin owner, T value) {
    }

    private final Map<String, Owned<DialogLibrary.Provided>> designs = new HashMap<>();
    private final Map<String, Owned<Map<String, byte[]>>> images = new HashMap<>();
    private final Map<String, Bound> behaviors = new HashMap<>();

    synchronized void design(final Plugin owner, final DialogDesign design) {
        final Owned<DialogLibrary.Provided> old = designs.get(design.id());
        checkOwner(owner, old == null ? null : old.owner(), "dialog", design.id());
        designs.put(design.id(), new Owned<>(owner, new DialogLibrary.Provided(design.json(), design.images())));
    }

    synchronized void images(final Plugin owner, final String set, final Map<String, byte[]> pngs) {
        final Owned<Map<String, byte[]>> old = images.get(set);
        checkOwner(owner, old == null ? null : old.owner(), "image set", set);
        images.put(set, new Owned<>(owner, Map.copyOf(pngs)));
    }

    synchronized void behavior(final Plugin owner, final String dialogId, final DialogBehavior behavior) {
        final Bound old = behaviors.get(dialogId);
        checkOwner(owner, old == null ? null : old.owner(), "behavior of dialog", dialogId);
        behaviors.put(dialogId, new Bound(owner, behavior));
    }

    /** 他のプラグインのものを黙って置き換えると、原因を探しにくいので断る。 */
    private static void checkOwner(final Plugin owner, final Plugin old, final String kind, final String name) {
        if (!owner.isEnabled()) {
            throw new IllegalStateException(owner.getName() + " is not enabled");
        }
        if (old != null && !old.equals(owner)) {
            throw new IllegalArgumentException(
                "the " + kind + " " + name + " is already registered by " + old.getName());
        }
    }

    /** @return パックの作り直しが要るか */
    synchronized boolean remove(final Plugin owner) {
        behaviors.values().removeIf(b -> b.owner().equals(owner));
        final boolean designsChanged = designs.values().removeIf(o -> o.owner().equals(owner));
        return images.values().removeIf(o -> o.owner().equals(owner)) || designsChanged;
    }

    /** なければ null */
    public synchronized Bound behavior(final String dialogId) {
        return behaviors.get(dialogId);
    }

    synchronized void provideTo(final DialogLibrary library) {
        library.provide(values(designs), values(images));
    }

    private static <T> Map<String, T> values(final Map<String, Owned<T>> owned) {
        return owned.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().value()));
    }
}
