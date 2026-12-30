package me.f0reach.magicaldialog.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.Map;
import me.f0reach.magicaldialog.config.PluginConfig.Delivery;
import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

class PluginConfigTest {
    private static PluginConfig config(final Map<String, Object> values) {
        final MemoryConfiguration config = new MemoryConfiguration();
        values.forEach(config::set);
        return PluginConfig.from(config);
    }

    private static Delivery delivery(final Map<String, Object> values) {
        return config(values).pack().delivery();
    }

    @Test
    void 設定が増える前のファイルでも今まで通りに配る() {
        assertTrue(config(Map.of()).web().enabled());
        assertEquals(Delivery.BUILT_IN, delivery(Map.of()));
    }

    @Test
    void パックの配り方を選べる() {
        final String url = "https://example.com/{hash}.zip";
        assertEquals(Delivery.URL, delivery(Map.of("pack.url", url)));
        assertEquals(Delivery.URL, delivery(Map.of("pack.url", url, "web.enabled", false)));
        assertEquals(Delivery.NONE, delivery(Map.of("pack.url", url, "pack.send", false)));
        assertEquals(Delivery.NONE, delivery(Map.of("web.enabled", false)));
        assertEquals(URI.create("https://example.com/abc.zip"), config(Map.of("pack.url", url)).pack().url("abc"));
    }

    @Test
    void 使えないURLは起動時に知らせる() {
        for (final String url : new String[] {"example.com/pack.zip", "file:///pack.zip", "https://exa mple.com/"}) {
            assertThrows(IllegalArgumentException.class, () -> delivery(Map.of("pack.url", url)), url);
        }
    }
}
