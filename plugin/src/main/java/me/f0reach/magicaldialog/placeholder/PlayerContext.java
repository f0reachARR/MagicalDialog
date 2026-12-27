package me.f0reach.magicaldialog.placeholder;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;
import me.clip.placeholderapi.PlaceholderAPI;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.dialog.Contents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * 1 人のプレイヤーに対するプレースホルダーの解決。
 *
 * @param item 一覧の枠の中なら、そこに入っている値。枠の外なら null
 */
public record PlayerContext(
    Player player,
    Contents contents,
    Map<String, String> item,
    Map<String, String> inputs,
    BiFunction<Player, String, String> papi
) implements RenderContext {

    /** PlaceholderAPI の有無を 1 か所で吸収する。 */
    public record Factory(BiFunction<Player, String, String> papi) {
        public static Factory detect() {
            return new Factory(Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null
                ? (player, token) -> token
                : PlaceholderAPI::setPlaceholders);
        }

        public PlayerContext create(
            final Player player, final Contents contents, final Map<String, String> inputs
        ) {
            return new PlayerContext(player, contents, null, inputs, papi);
        }
    }

    @Override
    public boolean hasPermission(final String permission) {
        return player.hasPermission(permission);
    }

    @Override
    public PlayerContext cell(final String list, final int index) {
        final Map<String, String> values = contents.item(list, index);
        return values == null ? null : new PlayerContext(player, contents, values, inputs, papi);
    }

    /** 中身のない一覧は、空の 1 ページとして扱う。 */
    private int list(final String name, final ToIntFunction<Contents.Page<?>> number, final int empty) {
        final Contents.Page<?> page = contents.lists().get(name);
        return page == null ? empty : number.applyAsInt(page);
    }

    @Override
    public String apply(final String token) {
        if (token.startsWith("%")) {
            final String value = papi.apply(player, token);
            return token.equals(value) ? null : value;
        }
        final String body = token.substring(1, token.length() - 1);
        final int colon = body.indexOf(':');
        if (colon > 0) {
            final String key = body.substring(colon + 1);
            return switch (body.substring(0, colon)) {
                case "arg" -> contents.args().getOrDefault(key, "");
                case "item" -> item == null ? null : item.getOrDefault(key, "");
                case "page" -> String.valueOf(list(key, Contents.Page::number, 1));
                case "pages" -> String.valueOf(list(key, Contents.Page::count, 1));
                case "count" -> String.valueOf(list(key, Contents.Page::total, 0));
                case "input" -> inputs.getOrDefault(key, "");
                default -> null;
            };
        }
        return switch (body) {
            case "player" -> player.getName();
            case "uuid" -> player.getUniqueId().toString();
            case "world" -> player.getWorld().getName();
            case "online" -> String.valueOf(Bukkit.getOnlinePlayers().size());
            case "max" -> String.valueOf(Bukkit.getMaxPlayers());
            case "level" -> String.valueOf(player.getLevel());
            case "health" -> String.valueOf((int) Math.ceil(player.getHealth()));
            case "ping" -> String.valueOf(player.getPing());
            case "x" -> String.valueOf(player.getLocation().getBlockX());
            case "y" -> String.valueOf(player.getLocation().getBlockY());
            case "z" -> String.valueOf(player.getLocation().getBlockZ());
            default -> null;
        };
    }
}
