package dev.f0reach.magicaldialog;

import dev.f0reach.magicaldialog.web.WebServer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** プレイヤーごとに適用済みのパックを覚え、古い場合だけ送り直す。 */
public final class PackSender {
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("magicaldialog".getBytes(StandardCharsets.UTF_8));

    private final Plugin plugin;
    private final DialogRegistry registry;
    private final WebServer web;
    private final boolean required;
    private final Component prompt;
    private final Map<UUID, String> applied = new ConcurrentHashMap<>();

    public PackSender(
        final Plugin plugin, final DialogRegistry registry, final WebServer web,
        final boolean required, final Component prompt
    ) {
        this.plugin = plugin;
        this.registry = registry;
        this.web = web;
        this.required = required;
        this.prompt = prompt;
    }

    /** 最新のパックが適用された状態で then を実行する。結果はプレイヤーのスレッドで返す。 */
    public void ensure(final Player player, final Runnable then, final Runnable failed) {
        final String hash = registry.snapshot().hash();
        if (hash.equals(applied.get(player.getUniqueId()))) {
            then.run();
            return;
        }
        final ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(
            PACK_ID, URI.create(web.urlFor(player) + "/pack/" + hash + ".zip"), hash);
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
            .packs(info)
            .required(required)
            .prompt(prompt)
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
                    plugin.getLogger().warning(player.getName() + " のリソースパック適用に失敗: " + status);
                }
                player.getScheduler().run(plugin, task -> (ok ? then : failed).run(), null);
            })
            .build());
    }

    public void forget(final Player player) {
        applied.remove(player.getUniqueId());
    }
}
