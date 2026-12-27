package me.f0reach.magicaldialog.example;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import me.f0reach.magicaldialog.api.DialogBehavior;
import me.f0reach.magicaldialog.api.DialogClick;
import me.f0reach.magicaldialog.api.ItemList;
import me.f0reach.magicaldialog.api.MagicalDialog;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Open it with {@code /magicaldialog open demo-shop}. */
public final class ShopPlugin extends JavaPlugin {
    private static final int START_BALANCE = 100;

    /** Stands for an economy plugin. */
    private final Map<UUID, Integer> balances = new ConcurrentHashMap<>();

    /** Players whose purchase has not finished, so that a second click does not buy twice. */
    private final Set<UUID> buying = ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        final MagicalDialog dialogs = MagicalDialog.get();
        // The look and the images go into the resource pack once, at startup
        dialogs.registerImages(this, ShopDialog.ICONS,
            Gem.ALL.stream().collect(Collectors.toMap(Gem::id, Art::gem)));
        dialogs.register(this, ShopDialog.design());
        dialogs.register(this, ConfirmDialog.design(this));

        // Prices, names and stock are read each time the dialog is drawn
        dialogs.bind(this, ShopDialog.ID, DialogBehavior.builder()
            .args(view -> Map.of("balance", String.valueOf(balance(view.player()))))
            .list("gems", ItemList.of(
                view -> Gem.ALL.stream().map(gem -> new Offer(gem, balance(view.player()) >= gem.price())).toList(),
                offer -> Map.of("id", offer.gem().id(), "name", offer.gem().name(),
                    "price", String.valueOf(offer.gem().price()), "affordable", String.valueOf(offer.affordable()))
            ).on("buy", (click, offer) -> buy(click.player(), offer.gem())))
            .build());
        dialogs.bind(this, ConfirmDialog.ID, DialogBehavior.builder()
            .args(view -> Map.of("balance", String.valueOf(balance(view.player()))))
            .on("yes", this::buyLater)
            .on("no", click -> click.open(ShopDialog.ID, click.args()))
            .build());
    }

    private record Offer(Gem gem, boolean affordable) {
    }

    private int balance(final Player player) {
        return balances.getOrDefault(player.getUniqueId(), START_BALANCE);
    }

    /** Always check again on the server. The balance may have changed since the dialog was drawn. */
    private boolean buy(final Player player, final Gem gem) {
        if (balance(player) < gem.price()) {
            player.sendRichMessage("<red>You cannot afford this");
            return false;
        }
        balances.put(player.getUniqueId(), balance(player) - gem.price());
        player.sendRichMessage("<green>You bought: " + gem.name());
        getLogger().info(player.getName() + " bought " + gem.id());
        return true;
    }

    /** Pretends that the purchase has to wait for a database. */
    private void buyLater(final DialogClick click) {
        final UUID buyer = click.player().getUniqueId();
        final Gem gem = Gem.ALL.stream().filter(g -> g.id().equals(click.args().get("gem"))).findFirst().orElseThrow();
        // Draw the dialog again when the purchase is done, not now
        click.defer();
        if (!buying.add(buyer)) {
            return;
        }
        getServer().getAsyncScheduler().runDelayed(this, task -> {
            final boolean scheduled = click.player().getScheduler().execute(this, () -> {
                buying.remove(buyer);
                if (buy(click.player(), gem)) {
                    click.refresh();
                } else {
                    click.close();
                }
            }, () -> buying.remove(buyer), 1);
            if (!scheduled) {
                buying.remove(buyer);
            }
        }, 200, TimeUnit.MILLISECONDS);
    }
}
