package me.f0reach.magicaldialog.core.pack;

import java.util.List;
import java.util.Optional;

/**
 * シェーダーの動作を確認したクライアントの版。
 *
 * <p>新しい版に対応するときは、バニラの {@code text.vsh} の差分を見て {@code resources/shaders/} に
 * 1 ファイル足し、ここに 1 行加える。ここにない版にはシェーダーを適用せず、通常のツールチップを送る。
 */
public enum ClientVersion {
    V26_2("26.2", 88, List.of(776)),
    V26_3("26.3", 97, List.of(777)),
    V26_4("26.4", 104, List.of(778, 779));

    private final String label;
    private final int packFormat;
    private final List<Integer> protocols;

    ClientVersion(final String label, final int packFormat, final List<Integer> protocols) {
        this.label = label;
        this.packFormat = packFormat;
        this.protocols = protocols;
    }

    public static Optional<ClientVersion> ofProtocol(final int protocol) {
        for (final ClientVersion version : values()) {
            if (version.protocols.contains(protocol)) {
                return Optional.of(version);
            }
        }
        return Optional.empty();
    }

    int packFormat() {
        return packFormat;
    }

    String shaderResource(final String stage) {
        return "/shaders/text-" + label + "." + stage;
    }

    String overlayDirectory() {
        return "shader_" + label.replace('.', '_');
    }
}
