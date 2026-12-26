package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.core.pack.PackBuilder;
import io.papermc.paper.dialog.DialogResponseView;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;

/**
 * クリックで往復するデータ。
 *
 * <p>クライアントは何でも送れるので、載せるのは対象の ID だけとし、実行内容は必ずサーバー側の定義から引く。
 */
record ClickPayload(String session, String target) {
    static final Key ID = Key.key(PackBuilder.NAMESPACE, "click");
    /** 入力欄のキーは英字で始まるため、送信値と衝突しない。 */
    private static final String SESSION_KEY = "_s";
    private static final String TARGET_KEY = "_t";
    private static final String BUTTON_PREFIX = "button.";

    static String buttonTarget(final int index) {
        return BUTTON_PREFIX + index;
    }

    static ClickPayload read(final DialogResponseView view) {
        return new ClickPayload(view.getText(SESSION_KEY), view.getText(TARGET_KEY));
    }

    boolean isComplete() {
        return session != null && target != null;
    }

    boolean isButton() {
        return target.startsWith(BUTTON_PREFIX);
    }

    /** 標準ボタンのアクション。対象が不正なら null */
    Design.Action buttonAction(final Design design) {
        try {
            final int index = Integer.parseInt(target.substring(BUTTON_PREFIX.length()));
            return index >= 0 && index < design.buttons().size() ? design.buttons().get(index).action() : null;
        } catch (final NumberFormatException e) {
            return null;
        }
    }

    /** session は 16 進数、target は検証済みの ID なので、エスケープは要らない。 */
    BinaryTagHolder toNbt() {
        return BinaryTagHolder.binaryTagHolder(
            "{" + SESSION_KEY + ":\"" + session + "\"," + TARGET_KEY + ":\"" + target + "\"}");
    }

    /** デザインの制約に合う入力値だけを取り出す。 */
    static Map<String, String> inputs(final Design design, final DialogResponseView view) {
        final Map<String, String> out = new HashMap<>();
        for (final Design.Input input : design.inputs()) {
            final String value = input(input, view);
            if (value != null) {
                out.put(input.key(), value);
            }
        }
        return out;
    }

    private static String input(final Design.Input input, final DialogResponseView view) {
        return switch (input.type()) {
            case BOOLEAN -> {
                final Boolean v = view.getBoolean(input.key());
                yield v == null ? null : v.toString();
            }
            case NUMBER -> {
                final Float v = view.getFloat(input.key());
                if (v == null || !Float.isFinite(v) || v < input.min() || v > input.max()) {
                    yield null;
                }
                yield v == Math.rint(v) ? String.valueOf(v.longValue()) : v.toString();
            }
            case OPTION -> {
                final String v = view.getText(input.key());
                yield v != null && input.options().contains(v) ? v : null;
            }
            case TEXT -> {
                final String v = view.getText(input.key());
                yield v == null || v.length() > input.maxLength() ? null : v;
            }
        };
    }
}
