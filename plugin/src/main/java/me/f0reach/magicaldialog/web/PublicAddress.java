package me.f0reach.magicaldialog.web;

import java.net.InetSocketAddress;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.entity.Player;

/** プレイヤーから見た、内蔵 HTTP サーバーの URL。 */
public final class PublicAddress {
    private static final Pattern HOST_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final Pattern IPV6 = Pattern.compile("\\[?([0-9A-Fa-f]*:[0-9A-Fa-f]*:[0-9A-Fa-f:.]*)");

    private final String configured;
    private final int port;

    /** @param configured 設定で指定された URL。空なら接続先から組み立てる */
    public PublicAddress(final String configured, final int port) {
        this.configured = configured.replaceAll("/+$", "");
        this.port = port;
    }

    /** @param player コンソールの場合は null */
    public String urlFor(final Player player) {
        final InetSocketAddress address = player == null ? null : player.getVirtualHost();
        return urlFor(address == null ? "" : address.getHostString());
    }

    /** @param joined プレイヤーが接続に使ったホスト名 */
    public String urlFor(final String joined) {
        return configured.isEmpty() ? "http://" + host(joined) + ":" + port : configured;
    }

    /**
     * 接続先ホスト名には、SRV 経由を示す末尾のドット、プロキシや Mod が足す \\0 以降の情報、
     * 26.4 の {@code ?_o=...} などが付く。先頭からホスト名として有効な部分だけを使う。
     */
    static String host(final String raw) {
        final Matcher ipv6 = IPV6.matcher(raw);
        if (ipv6.lookingAt()) {
            return "[" + ipv6.group(1) + "]";
        }
        final Matcher name = HOST_NAME.matcher(raw);
        return name.lookingAt() ? name.group().replaceAll("\\.+$", "") : "127.0.0.1";
    }
}
