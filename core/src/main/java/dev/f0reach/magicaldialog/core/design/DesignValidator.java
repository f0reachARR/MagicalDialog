package dev.f0reach.magicaldialog.core.design;

import dev.f0reach.magicaldialog.core.text.Template;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public final class DesignValidator {
    public static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");
    private static final Pattern INPUT_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    private DesignValidator() {
    }

    public static void validate(final Design d, final boolean allowConsole) throws InvalidDesignException {
        check(d.format() == Design.FORMAT, "未対応の形式です: " + d.format());
        check(d.id() != null && ID.matcher(d.id()).matches(), "ID は英小文字・数字・_・- の 64 文字以内です");
        // 幅は中央揃えの計算を整数にするため偶数。上限は plain_message の width の上限。
        check(d.width() >= 40 && d.width() <= 1024 && d.width() % 2 == 0, "幅は 40〜1024 の偶数です");
        check(d.height() >= 26 && d.height() <= 512 && (d.height() - 8) % 9 == 0, "高さは 9n+8（26〜512）です");
        check(d.scale() >= 1 && d.scale() <= 4, "解像度は 1〜4 倍です");
        check(d.elements().size() <= 512, "要素が多すぎます");
        check(d.layers().size() <= 256, "レイヤーが多すぎます");
        check(d.buttons().size() <= 64 && d.inputs().size() <= 64, "ボタンまたは入力欄が多すぎます");

        final Set<String> ids = new HashSet<>();
        for (final Design.Element e : d.elements()) {
            check(e != null && e.id() != null && KEY.matcher(e.id()).matches(), "要素 ID が不正です");
            check(ids.add(e.id()), "要素 ID が重複しています: " + e.id());
            check(e.type() != null, "要素の種類が不正です: " + e.id());
            check(e.w() > 0 && e.h() > 0 && e.w() <= 2048 && e.h() <= 2048, "要素の大きさが不正です: " + e.id());
            check(Math.abs((long) e.x()) <= 4096 && Math.abs((long) e.y()) <= 4096, "要素の位置が不正です: " + e.id());
            check(e.color() == null || !e.isLive() || COLOR.matcher(e.color()).matches(), "色が不正です: " + e.id());
            template(e.isLive() ? e.text() : null, e.id());
            template(e.tooltip(), e.id());
            action(e.action(), allowConsole, e.id());
            if (e.when() != null) {
                check(e.when().type() != null, "表示条件が不正です: " + e.id());
            }
        }
        for (final Design.Element e : d.elements()) {
            if (e.hoverOf() != null) {
                check(e.type().isBaked(), "ホバー時に出せるのはパネル・文字・画像だけです: " + e.id());
                check(d.element(e.hoverOf()).filter(t -> t.hoverOf() == null && !t.isLive()).isPresent(),
                    "ホバー元の要素が不正です: " + e.id());
            }
        }
        final Set<String> layerKeys = new HashSet<>();
        for (final Design.Layer l : d.layers()) {
            check(l != null && l.key() != null && KEY.matcher(l.key()).matches(), "レイヤーのキーが不正です");
            check(layerKeys.add(l.key()), "レイヤーのキーが重複しています");
            check(l.x() >= 0 && l.y() >= 0 && l.w() > 0 && l.h() > 0
                && l.x() + l.w() <= d.width() && l.y() + l.h() <= d.height(), "レイヤーがキャンバスの外に出ています");
            check(l.element() == null || ids.contains(l.element()), "レイヤーの参照先がありません");
            check(l.hover() == null || ids.contains(l.hover()), "レイヤーのホバー元がありません");
        }
        final Set<String> inputKeys = new HashSet<>();
        for (final Design.Input i : d.inputs()) {
            check(i != null && i.key() != null && INPUT_KEY.matcher(i.key()).matches(), "入力欄のキーは英字で始まる英数字です");
            check(inputKeys.add(i.key()), "入力欄のキーが重複しています: " + i.key());
            check(i.type() != null, "入力欄の種類が不正です");
            template(i.label(), i.key());
            check(i.width() <= 1024, "入力欄の幅は 1024 以下です");
            switch (i.type()) {
                case OPTION -> {
                    check(!i.options().isEmpty(), "選択肢がありません: " + i.key());
                    check(new HashSet<>(i.options()).size() == i.options().size(), "選択肢が重複しています: " + i.key());
                }
                case NUMBER -> {
                    check(i.min() < i.max(), "最小値は最大値より小さくしてください: " + i.key());
                    check(i.step() >= 0, "刻み幅が不正です: " + i.key());
                }
                case TEXT -> check(i.initial().length() <= i.maxLength(),
                    "初期値が最大文字数を超えています: " + i.key());
                default -> {
                }
            }
        }
        for (final Design.Button b : d.buttons()) {
            check(b != null && b.width() <= 1024, "ボタンの幅は 1024 以下です");
            template(b.label(), b.label());
            template(b.tooltip(), b.label());
            action(b.action(), allowConsole, "標準ボタン「" + b.label() + "」");
        }
    }

    /** 開くときに初めて失敗しないよう、値を埋めない状態で一度変換してみる。 */
    private static void template(final String text, final String where) throws InvalidDesignException {
        if (text == null) {
            return;
        }
        check(text.indexOf('§') < 0, "§ は使えません。色は <green> のように書いてください: " + where);
        try {
            Template.render(text, token -> null);
        } catch (final RuntimeException e) {
            throw new InvalidDesignException("文字の書式が不正です: " + where + "（" + e.getMessage() + "）");
        }
    }

    private static void action(
        final Design.Action a, final boolean allowConsole, final String where
    ) throws InvalidDesignException {
        if (a == null) {
            return;
        }
        check(a.type() != null, "動作の種類が不正です: " + where);
        check(!a.type().needsValue() || a.value() != null && !a.value().isBlank(), "動作の内容が空です: " + where);
        check(a.type() != ActionType.OPEN || ID.matcher(a.value()).matches(), "開く先の ID が不正です: " + where);
        check(a.type() != ActionType.URL || a.value().startsWith("https://") || a.value().startsWith("http://"),
            "URL は http(s) のみです: " + where);
        check(a.type() != ActionType.URL || Template.url(a.value(), token -> "x") != null,
            "URL の形が正しくありません: " + where);
        check(allowConsole || a.type() != ActionType.CONSOLE,
            "コンソール実行は無効です（config.yml の console-actions）: " + where);
    }

    private static void check(final boolean ok, final String message) throws InvalidDesignException {
        if (!ok) {
            throw new InvalidDesignException(message);
        }
    }
}
