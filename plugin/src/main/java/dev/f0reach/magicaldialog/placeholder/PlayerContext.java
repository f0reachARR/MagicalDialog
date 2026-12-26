package dev.f0reach.magicaldialog.placeholder;

import dev.f0reach.magicaldialog.core.text.RenderContext;
import java.util.Map;
import java.util.function.BiFunction;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** 1 人のプレイヤーに対するプレースホルダーの解決。 */
public record PlayerContext(
    Player player,
    Map<String, String> args,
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
            final Player player, final Map<String, String> args, final Map<String, String> inputs
        ) {
            return new PlayerContext(player, args, inputs, papi);
        }
    }

    @Override
    public boolean hasPermission(final String permission) {
        return player.hasPermission(permission);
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
                case "arg" -> args.getOrDefault(key, "");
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
