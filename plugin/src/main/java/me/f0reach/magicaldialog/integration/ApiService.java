package me.f0reach.magicaldialog.integration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.api.DialogBehavior;
import me.f0reach.magicaldialog.api.DialogDesign;
import me.f0reach.magicaldialog.api.MagicalDialog;
import me.f0reach.magicaldialog.api.OpenResult;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.dialog.DialogService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

/** 他のプラグインに見せる入口。 */
public final class ApiService implements MagicalDialog, Listener {
    private final DialogLibrary library;
    private final Registrations registrations;
    private final LibraryLoader loader;
    private final DialogService service;

    public ApiService(
        final DialogLibrary library, final Registrations registrations, final LibraryLoader loader,
        final DialogService service
    ) {
        this.library = library;
        this.registrations = registrations;
        this.loader = loader;
        this.service = service;
    }

    @Override
    public CompletableFuture<Void> register(final Plugin owner, final DialogDesign design) {
        final DialogLibrary.Provided dialog = new DialogLibrary.Provided(design.json(), design.images());
        try {
            library.check(dialog);
        } catch (final InvalidDesignException | IOException | RuntimeException e) {
            throw new IllegalArgumentException("dialog " + design.id() + ": " + e.getMessage(), e);
        }
        registrations.design(owner, design.id(), dialog);
        return loader.request();
    }

    @Override
    public CompletableFuture<Void> registerImages(
        final Plugin owner, final String set, final Map<String, byte[]> pngs
    ) {
        if (!DesignValidator.KEY.matcher(set).matches()) {
            throw new IllegalArgumentException("invalid name of an image set: " + set);
        }
        pngs.forEach((name, png) -> {
            if (!isPng(png)) {
                throw new IllegalArgumentException("the image " + set + "/" + name + " is not a readable PNG");
            }
        });
        registrations.images(owner, set, pngs);
        return loader.request();
    }

    private static boolean isPng(final byte[] png) {
        try {
            return ImageIO.read(new ByteArrayInputStream(png)) != null;
        } catch (final IOException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public void bind(final Plugin owner, final String dialogId, final DialogBehavior behavior) {
        registrations.behavior(owner, dialogId, behavior);
    }

    @Override
    public CompletableFuture<OpenResult> open(
        final Player player, final String dialogId, final Map<String, String> args
    ) {
        return service.request(player, dialogId, args, null).copy();
    }

    @Override
    public CompletableFuture<OpenResult> open(
        final Plugin owner, final Player player, final String dialogId, final Map<String, String> args,
        final DialogBehavior behavior
    ) {
        return service.request(player, dialogId, args, new Bound(owner, behavior)).copy();
    }

    @EventHandler
    public void onPluginDisable(final PluginDisableEvent event) {
        if (registrations.remove(event.getPlugin())) {
            loader.request();
        }
    }
}
