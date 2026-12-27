package me.f0reach.magicaldialog.dialog;

import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;

/** 処理の間に、別のプラグインなどがチェスト型の画面を開いたかを見分ける。 */
public final class OpenedInventory {
    private OpenedInventory() {
    }

    /**
     * チェスト型のメニューからダイアログを開くと、サーバーではそのメニューが開いたままなので、変わったかどうかで見分ける。
     *
     * @param before 処理の前の {@link Player#getOpenInventory()}
     */
    public static boolean since(final Player player, final InventoryView before) {
        final InventoryView now = player.getOpenInventory();
        return switch (now.getType()) {
            case CRAFTING, CREATIVE -> false;
            default -> now != before;
        };
    }
}
