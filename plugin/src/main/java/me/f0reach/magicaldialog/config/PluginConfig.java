package me.f0reach.magicaldialog.config;

import java.time.Duration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;

/** config.yml の内容。既定値はここにだけ書く。 */
public record PluginConfig(Web web, Pack pack, boolean consoleActions, boolean hoverEffects, boolean bedrock) {
    public record Web(String bind, int port, String publicUrl, Duration tokenLifetime) {
    }

    /** @param prompt 空なら null。プレイヤーの言語の既定文を使う */
    public record Pack(boolean sendOnJoin, boolean required, Component prompt) {
    }

    public PluginConfig withBedrock(final boolean enabled) {
        return new PluginConfig(web, pack, consoleActions, hoverEffects, enabled);
    }

    public static PluginConfig from(final ConfigurationSection config) {
        return new PluginConfig(
            new Web(
                config.getString("web.bind", "0.0.0.0"),
                config.getInt("web.port", 8123),
                config.getString("web.public-url", ""),
                Duration.ofHours(Math.max(1, config.getLong("web.token-hours", 12)))),
            new Pack(
                config.getBoolean("pack.send-on-join", true),
                config.getBoolean("pack.required", false),
                prompt(config.getString("pack.prompt", ""))),
            config.getBoolean("console-actions", false),
            config.getBoolean("hover-effects", true),
            config.getBoolean("bedrock", true));
    }

    private static Component prompt(final String text) {
        return text.isBlank() ? null : MiniMessage.miniMessage().deserialize(text);
    }
}
