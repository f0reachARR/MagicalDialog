package dev.f0reach.magicaldialog.design;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public final class DesignValidator {
    public static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");
    private static final Pattern INPUT_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Set<String> ELEMENT_TYPES = Set.of("box", "image", "live", "hotspot");
    private static final Set<String> ACTION_TYPES =
        Set.of("none", "command", "console", "open", "close", "url", "copy", "event");
    private static final Set<String> CONDITION_TYPES = Set.of("permission", "equals", "notEquals");
    private static final Set<String> INPUT_TYPES = Set.of("text", "boolean", "number", "option");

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
            check(ELEMENT_TYPES.contains(e.type()), "要素の種類が不正です: " + e.type());
            check(e.w() > 0 && e.h() > 0 && e.w() <= 2048 && e.h() <= 2048, "要素の大きさが不正です: " + e.id());
            check(Math.abs((long) e.x()) <= 4096 && Math.abs((long) e.y()) <= 4096, "要素の位置が不正です: " + e.id());
            check(e.color() == null || !e.isLive() || COLOR.matcher(e.color()).matches(), "色が不正です: " + e.id());
            action(e.action(), allowConsole);
            if (e.when() != null) {
                check(CONDITION_TYPES.contains(e.when().type()), "表示条件が不正です: " + e.id());
            }
        }
        final Set<String> layerKeys = new HashSet<>();
        for (final Design.Layer l : d.layers()) {
            check(l != null && l.key() != null && KEY.matcher(l.key()).matches(), "レイヤーのキーが不正です");
            check(layerKeys.add(l.key()), "レイヤーのキーが重複しています");
            check(l.x() >= 0 && l.y() >= 0 && l.w() > 0 && l.h() > 0
                && l.x() + l.w() <= d.width() && l.y() + l.h() <= d.height(), "レイヤーがキャンバスの外に出ています");
            check(l.element() == null || ids.contains(l.element()), "レイヤーの参照先がありません");
        }
        final Set<String> inputKeys = new HashSet<>();
        for (final Design.Input i : d.inputs()) {
            check(i != null && i.key() != null && INPUT_KEY.matcher(i.key()).matches(), "入力欄のキーは英字で始まる英数字です");
            check(inputKeys.add(i.key()), "入力欄のキーが重複しています: " + i.key());
            check(INPUT_TYPES.contains(i.type()), "入力欄の種類が不正です");
            check(i.width() <= 1024, "入力欄の幅は 1024 以下です");
            switch (i.type()) {
                case "option" -> {
                    check(!i.options().isEmpty(), "選択肢がありません: " + i.key());
                    check(new HashSet<>(i.options()).size() == i.options().size(), "選択肢が重複しています: " + i.key());
                }
                case "number" -> {
                    check(i.min() < i.max(), "最小値は最大値より小さくしてください: " + i.key());
                    check(i.step() >= 0, "刻み幅が不正です: " + i.key());
                }
                case "text" -> check(i.initial().length() <= (i.maxLength() <= 0 ? 32 : i.maxLength()),
                    "初期値が最大文字数を超えています: " + i.key());
                default -> {
                }
            }
        }
        for (final Design.Button b : d.buttons()) {
            check(b != null && b.width() <= 1024, "ボタンの幅は 1024 以下です");
            action(b.action(), allowConsole);
        }
    }

    private static void action(final Design.Action a, final boolean allowConsole) throws InvalidDesignException {
        if (a == null) {
            return;
        }
        check(ACTION_TYPES.contains(a.type()), "アクションが不正です: " + a.type());
        final boolean needsValue = !a.type().equals("none") && !a.type().equals("close");
        check(!needsValue || a.value() != null && !a.value().isBlank(), "アクションの値が空です");
        if (a.type().equals("open")) {
            check(ID.matcher(a.value()).matches(), "開く先の ID が不正です: " + a.value());
        }
        if (a.type().equals("url")) {
            check(a.value().startsWith("https://") || a.value().startsWith("http://"), "URL は http(s) のみです");
        }
        check(allowConsole || !a.type().equals("console"),
            "コンソール実行は無効です（config.yml の console-actions）");
    }

    private static void check(final boolean ok, final String message) throws InvalidDesignException {
        if (!ok) {
            throw new InvalidDesignException(message);
        }
    }
}
