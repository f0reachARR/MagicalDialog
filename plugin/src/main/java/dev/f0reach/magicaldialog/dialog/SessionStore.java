package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.core.pack.CompiledDialog;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** プレイヤーごとに最後に表示したダイアログを覚える。 */
final class SessionStore {
    private static final int TOKEN_BYTES = 12;

    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    Session create(final CompiledDialog dialog, final Map<String, String> args) {
        final byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return new Session(HexFormat.of().formatHex(bytes), dialog, args);
    }

    void put(final UUID player, final Session session) {
        sessions.put(player, session);
    }

    Optional<Session> find(final UUID player, final String token) {
        return Optional.ofNullable(sessions.get(player)).filter(s -> s.token().equals(token));
    }

    void remove(final UUID player, final Session session) {
        sessions.remove(player, session);
    }

    void remove(final UUID player) {
        sessions.remove(player);
    }
}
