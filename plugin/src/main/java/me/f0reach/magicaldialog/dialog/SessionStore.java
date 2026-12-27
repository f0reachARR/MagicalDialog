package me.f0reach.magicaldialog.dialog;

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

    String newToken() {
        final byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    void put(final UUID player, final Session session) {
        sessions.put(player, session);
    }

    Optional<Session> find(final UUID player, final String token) {
        return Optional.ofNullable(sessions.get(player)).filter(s -> s.token().equals(token));
    }

    /** 描き直した後のものも含めて、同じ画面なら返す。 */
    Optional<Session> findScreen(final UUID player, final Object screen) {
        return Optional.ofNullable(sessions.get(player)).filter(s -> s.screen() == screen);
    }

    void remove(final UUID player) {
        sessions.remove(player);
    }
}
