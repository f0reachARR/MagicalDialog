package me.f0reach.magicaldialog.web;

import java.util.LinkedHashMap;
import java.util.Map;

/** 表示のたびに作る画像の置き場。最近使ったものだけを残す。 */
public final class HostedImages {
    private static final int LIMIT = 256;

    private final Map<String, byte[]> images = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<String, byte[]> eldest) {
            return size() > LIMIT;
        }
    };

    /** @param name 内容ごとに決まる、推測できない名前 */
    public synchronized void put(final String name, final byte[] png) {
        images.put(name, png);
    }

    /** @return なければ null */
    public synchronized byte[] get(final String name) {
        return images.get(name);
    }

    public static String path(final String name) {
        return ImageRoute.PREFIX + name + ImageRoute.SUFFIX;
    }
}
