package me.f0reach.magicaldialog.config;

import java.net.URI;
import java.time.Duration;
import me.f0reach.magicaldialog.core.message.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;

/** config.yml の内容。既定値はここにだけ書く。 */
public record PluginConfig(Web web, Pack pack, boolean consoleActions, boolean hoverEffects, boolean bedrock) {
    /** @param enabled false なら HTTP のポートを開かない。デザイナーも使えない */
    public record Web(boolean enabled, String bind, int port, String publicUrl, Duration tokenLifetime) {
    }

    /** リソースパックをプレイヤーに届ける方法。 */
    public enum Delivery {
        /** 内蔵の HTTP サーバーから配る。 */
        BUILT_IN,
        /** 書き出したファイルを管理者が置いた URL から配る。 */
        URL,
        /** 送らない。サーバー全体のリソースパックなどで、別に適用されている。 */
        NONE
    }

    /**
     * @param url    {@link Delivery#URL} のときの URL。{@code {hash}} は SHA-1 に置き換える
     * @param prompt 空なら null。プレイヤーの言語の既定文を使う
     */
    public record Pack(Delivery delivery, String url, boolean sendOnJoin, boolean required, Component prompt) {
        public URI url(final String hash) {
            return URI.create(url.replace("{hash}", hash));
        }
    }

    public PluginConfig withBedrock(final boolean enabled) {
        return new PluginConfig(web, pack, consoleActions, hoverEffects, enabled);
    }

    /** @throws IllegalArgumentException 直さないと動かせない設定があるとき。文は利用者に見せられる */
    public static PluginConfig from(final ConfigurationSection config) {
        final boolean web = config.getBoolean("web.enabled", true);
        final String url = config.getString("pack.url", "").strip();
        return new PluginConfig(
            new Web(
                web,
                config.getString("web.bind", "0.0.0.0"),
                config.getInt("web.port", 8123),
                config.getString("web.public-url", ""),
                Duration.ofHours(Math.max(1, config.getLong("web.token-hours", 12)))),
            new Pack(
                delivery(config.getBoolean("pack.send", true), url, web),
                url,
                config.getBoolean("pack.send-on-join", true),
                config.getBoolean("pack.required", false),
                prompt(config.getString("pack.prompt", ""))),
            config.getBoolean("console-actions", false),
            config.getBoolean("hover-effects", true),
            config.getBoolean("bedrock", true));
    }

    private static Delivery delivery(final boolean send, final String url, final boolean web) {
        if (!url.isEmpty() && !isHttp(url)) {
            throw new IllegalArgumentException(Text.BAD_PACK_URL.of(url).toString());
        }
        if (!send) {
            return Delivery.NONE;
        }
        if (!url.isEmpty()) {
            return Delivery.URL;
        }
        return web ? Delivery.BUILT_IN : Delivery.NONE;
    }

    private static boolean isHttp(final String url) {
        try {
            final URI uri = URI.create(url.replace("{hash}", "0"));
            return uri.getHost() != null && ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()));
        } catch (final IllegalArgumentException e) {
            return false;
        }
    }

    private static Component prompt(final String text) {
        return text.isBlank() ? null : MiniMessage.miniMessage().deserialize(text);
    }
}
