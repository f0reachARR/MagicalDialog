package me.f0reach.magicaldialog.integration;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.message.Text;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;

/** ダイアログを読み込む時期を決める。パックの生成は重いので、まとめて 1 回で済ませる。 */
public final class LibraryLoader implements Listener {
    private final Plugin plugin;
    private final DialogLibrary library;
    private final Registrations registrations;
    private final Runnable loaded;
    private final AtomicBoolean waiting = new AtomicBoolean();
    private volatile boolean started;
    /** 次の読み込みが終わったとき。 */
    private CompletableFuture<Void> next = new CompletableFuture<>();

    /** @param loaded 最初の読み込みが終わったとき */
    public LibraryLoader(
        final Plugin plugin, final DialogLibrary library, final Registrations registrations, final Runnable loaded
    ) {
        this.plugin = plugin;
        this.library = library;
        this.registrations = registrations;
        this.loaded = loaded;
    }

    /** 起動した後に有効になった場合は、ServerLoadEvent が来ない。 */
    public void start() {
        Bukkit.getGlobalRegionScheduler().execute(plugin, this::first);
    }

    /** 全プラグインが登録を終えた後、最初のプレイヤーが入る前。 */
    @EventHandler
    public void onServerLoad(final ServerLoadEvent event) {
        first();
    }

    private void first() {
        if (started) {
            return;
        }
        started = true;
        try {
            reload();
            loaded.run();
        } catch (final IOException e) {
            plugin.getLogger().log(Level.SEVERE, Text.CANNOT_START.of().toString(), e);
            Bukkit.getPluginManager().disablePlugin(plugin);
        }
    }

    public void reload() throws IOException {
        final CompletableFuture<Void> done = renew();
        try {
            registrations.provideTo(library);
            library.reload();
        } catch (final IOException | RuntimeException e) {
            done.completeExceptionally(e);
            throw e;
        }
        done.complete(null);
    }

    /** 今までの登録は、この後の読み込みで反映される。それより後の登録は、次の読み込みを待つ。 */
    private synchronized CompletableFuture<Void> renew() {
        final CompletableFuture<Void> done = next;
        next = new CompletableFuture<>();
        return done;
    }

    private synchronized CompletableFuture<Void> next() {
        return next;
    }

    public void stop() {
        renew().completeExceptionally(new IllegalStateException("MagicalDialog was disabled"));
    }

    /**
     * 登録が変わったとき。起動した後なら、同じティックの変更をまとめて反映する。
     *
     * @return 反映が終わったとき
     */
    CompletableFuture<Void> request() {
        final CompletableFuture<Void> result = next().copy();
        if (!started || !plugin.isEnabled() || !waiting.compareAndSet(false, true)) {
            return result;
        }
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, tick ->
            Bukkit.getAsyncScheduler().runNow(plugin, task -> {
                waiting.set(false);
                try {
                    reload();
                } catch (final IOException | RuntimeException e) {
                    plugin.getLogger().log(Level.WARNING, Text.RELOAD_FAILED_LOG.of().toString(), e);
                }
            }), 1);
        return result;
    }
}
