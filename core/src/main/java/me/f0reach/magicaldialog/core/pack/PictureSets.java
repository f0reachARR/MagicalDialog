package me.f0reach.magicaldialog.core.pack;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.imageio.ImageIO;

/** 他のプラグインが登録した画像。組の名前と画像の名前で引く。 */
public final class PictureSets {
    public static final PictureSets EMPTY = new PictureSets(Map.of());

    private final Map<String, Map<String, byte[]>> sets;
    /** 一覧では、同じ画像を同じ大きさで何度も使う。 */
    private final Map<Fitted, BufferedImage> fitted = new HashMap<>();

    private record Fitted(String set, String name, int w, int h) {
    }

    /** @param sets 組の名前、画像の名前ごとの PNG */
    public PictureSets(final Map<String, Map<String, byte[]>> sets) {
        // パックの内容が起動のたびに変わらないよう、名前順に並べる
        this.sets = new TreeMap<>();
        sets.forEach((set, images) -> this.sets.put(set, new TreeMap<>(images)));
    }

    public Set<String> sets() {
        return new TreeSet<>(sets.keySet());
    }

    /** 登録されていない組なら空。 */
    public List<String> names(final String set) {
        return List.copyOf(sets.getOrDefault(set, Map.of()).keySet());
    }

    public byte[] png(final String set, final String name) {
        return sets.get(set).get(name);
    }

    /** 縮めた画像を手放す。画像が多いと大きくなるので、パックを作り終えたら呼ぶ。 */
    public void trim() {
        fitted.clear();
    }

    /** 縦横比を保って、指定した大きさの中央に収めた画像。 */
    public BufferedImage fitted(final String set, final String name, final int w, final int h) throws IOException {
        final Fitted key = new Fitted(set, name, w, h);
        BufferedImage image = fitted.get(key);
        if (image == null) {
            final BufferedImage source = ImageIO.read(new ByteArrayInputStream(png(set, name)));
            if (source == null) {
                throw new IOException(set + "/" + name);
            }
            image = Images.fit(source, w, h);
            fitted.put(key, image);
        }
        return image;
    }
}
