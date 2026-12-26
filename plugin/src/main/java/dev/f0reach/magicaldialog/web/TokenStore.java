package dev.f0reach.magicaldialog.web;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** デザイナー用の期限付きトークン。サーバーを再起動すると無効になる。 */
public final class TokenStore {
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Instant> tokens = new ConcurrentHashMap<>();
    private final Duration lifetime;

    public TokenStore(final Duration lifetime) {
        this.lifetime = lifetime;
    }

    public String issue() {
        final Instant now = Instant.now();
        tokens.values().removeIf(now::isAfter);
        final byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        final String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.put(token, now.plus(lifetime));
        return token;
    }

    public boolean isValid(final String token) {
        final Instant expiry = tokens.get(token);
        return expiry != null && Instant.now().isBefore(expiry);
    }
}
