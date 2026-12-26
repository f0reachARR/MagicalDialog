package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.core.pack.ClientVersion;
import dev.f0reach.magicaldialog.core.pack.HoverShader;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** ホバー表示のタイル列を、枠のないツールチップに包む。 */
final class HoverOverlay {
    private static final NamespacedKey STYLE =
        new NamespacedKey(HoverShader.TOOLTIP_STYLE.namespace(), HoverShader.TOOLTIP_STYLE.value());

    private HoverOverlay() {
    }

    /** @return シェーダーを確認していない版のクライアントには null */
    static Function<Component, HoverEvent<?>> forPlayer(final Player player) {
        return ClientVersion.ofProtocol(player.getProtocolVersion()).isPresent() ? HoverOverlay::wrap : null;
    }

    /** 枠の見た目を変えられるのはアイテムのツールチップだけなので、名前にタイル列を入れたアイテムを使う。 */
    private static HoverEvent<?> wrap(final Component tiles) {
        final ItemStack item = new ItemStack(Material.STONE);
        item.editMeta(meta -> {
            meta.itemName(tiles);
            meta.setTooltipStyle(STYLE);
        });
        return item.asHoverEvent();
    }
}
