package me.f0reach.magicaldialog.pack;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import me.f0reach.magicaldialog.config.PluginConfig;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.web.PublicAddress;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** プレイヤーごとに適用済みのパックを覚え、古い場合だけ送り直す。別に適用されている設定なら、何も送らない。 */
public final class PackSender implements Listener {
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("magicaldialog".getBytes(StandardCharsets.UTF_8));

    private final Plugin plugin;
    private final DialogLibrary library;
    private final PublicAddress address;
    private final PluginConfig.Pack config;
    private final Predicate<Player> bedrock;
    private final Map<UUID, String> applied = new ConcurrentHashMap<>();

    public PackSender(
        final Plugin plugin, final DialogLibrary library, final PublicAddress address,
        final PluginConfig.Pack config, final Predicate<Player> bedrock
    ) {
        this.plugin = plugin;
        this.library = library;
        this.address = address;
        this.config = config;
        this.bedrock = bedrock;
    }

    /** 指定した版のパックが適用された状態で then を実行する。結果はプレイヤーのスレッドで返す。 */
    public void ensure(final Player player, final String hash, final Runnable then, final Consumer<ResourcePackStatus> failed) {
        if (config.delivery() == PluginConfig.Delivery.NONE || hash.equals(applied.get(player.getUniqueId()))) {
            then.run();
            return;
        }
        final ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(
            PACK_ID, config.delivery() == PluginConfig.Delivery.URL ? config.url(hash)
                : URI.create(address.urlFor(player) + "/pack/" + hash + ".zip"), hash);
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
            .packs(info)
            .required(config.required())
            .prompt(config.prompt() != null ? config.prompt()
                : Component.text(Text.PACK_PROMPT.of().in(player.locale()), NamedTextColor.YELLOW))
            .replace(false)
            .callback((id, status, audience) -> {
                // DISCARDED は、同じ ID の新しい要求に置き換えられたことを示す
                if (status.intermediate() || status == ResourcePackStatus.DISCARDED) {
                    return;
                }
                final boolean ok = status == ResourcePackStatus.SUCCESSFULLY_LOADED;
                if (ok) {
                    applied.put(player.getUniqueId(), hash);
                } else {
                    applied.remove(player.getUniqueId());
                    plugin.getLogger().warning(Text.PACK_FAILED.of(player.getName(), status).toString());
                }
                player.getScheduler().run(plugin, task -> {
                    if (ok) {
                        then.run();
                    } else {
                        failed.accept(status);
                    }
                }, null);
            })
            .build());
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        final DialogLibrary.Snapshot snapshot = library.snapshot();
        if (config.sendOnJoin() && !snapshot.dialogs().isEmpty()
            && !bedrock.test(event.getPlayer())) {
            ensure(event.getPlayer(), snapshot.hash(), () -> { }, status -> { });
        }
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        applied.remove(event.getPlayer().getUniqueId());
    }
}
