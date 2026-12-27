package me.f0reach.magicaldialog.core.design;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import me.f0reach.magicaldialog.core.message.Message;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.text.Template;

public final class DesignValidator {
    public static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");
    public static final Pattern KEY = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");
    private static final Pattern INPUT_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    /** 統合版では画像と文字の重なり順の間に収める必要がある。 */
    private static final int MAX_FIGURES = 32;
    /** 統合版で画像に使える重なり順。この上に文字を置く。 */
    private static final int MAX_PICTURES = 298;
    private static final int MAX_CELLS = 64;
    private static final int MAX_PICTURE = 256;
    private static final int MAX_FRAMES = 64;
    /** 統合版では、これより遅くできない。 */
    private static final int MAX_FRAME_TICKS = 20;
    /** ブラウザーによっては、これより長い画像を作れない。 */
    private static final int MAX_STRIP_HEIGHT = 32767;
    /** 1 枚の展開後の大きさ。最大のキャンバスを最大の解像度で焼いた画像 2 枚分。 */
    private static final long MAX_LAYER_PIXELS = 2L * 4096 * 2048;

    private DesignValidator() {
    }

    public static void validate(final Design d, final boolean allowConsole) throws InvalidDesignException {
        check(d.format() == Design.FORMAT, Text.UNSUPPORTED_FORMAT.of(d.format()));
        check(d.id() != null && ID.matcher(d.id()).matches(), Text.BAD_ID.of());
        // 幅は中央揃えの計算を整数にするため偶数。上限は plain_message の width の上限。
        check(d.width() >= 40 && d.width() <= 1024 && d.width() % 2 == 0, Text.BAD_WIDTH.of());
        check(d.height() >= 26 && d.height() <= 512 && (d.height() - 8) % 9 == 0, Text.BAD_HEIGHT.of());
        check(d.scale() >= 1 && d.scale() <= 4, Text.BAD_SCALE.of());
        check(d.elements().size() <= 512, Text.TOO_MANY_ELEMENTS.of());
        check(d.layers().size() <= 256, Text.TOO_MANY_LAYERS.of());
        check(d.buttons().size() <= 64 && d.inputs().size() <= 64, Text.TOO_MANY_WIDGETS.of());

        final Set<String> lists = new HashSet<>();
        for (final Design.Grid l : d.lists()) {
            check(l != null && l.key() != null && KEY.matcher(l.key()).matches(), Text.BAD_LIST_KEY.of());
            check(lists.add(l.key()), Text.DUPLICATE_LIST_KEY.of(l.key()));
            check(l.columns() >= 1 && l.rows() >= 1 && l.columns() <= MAX_CELLS && l.rows() <= MAX_CELLS
                && l.size() <= MAX_CELLS && (l.columns() == 1 || l.dx() > 0) && (l.rows() == 1 || l.dy() > 0)
                && l.dx() >= 0 && l.dy() >= 0 && l.dx() <= 1024 && l.dy() <= 1024, Text.BAD_LIST_SIZE.of(l.key(), MAX_CELLS));
        }
        final Set<String> ids = new HashSet<>();
        for (final Design.Element e : d.elements()) {
            check(e != null && e.id() != null && KEY.matcher(e.id()).matches(), Text.BAD_ELEMENT_ID.of());
            check(ids.add(e.id()), Text.DUPLICATE_ELEMENT_ID.of(e.id()));
            check(e.type() != null, Text.BAD_ELEMENT_TYPE.of(e.id()));
            check(e.w() > 0 && e.h() > 0 && e.w() <= 2048 && e.h() <= 2048, Text.BAD_ELEMENT_SIZE.of(e.id()));
            check(Math.abs((long) e.x()) <= 4096 && Math.abs((long) e.y()) <= 4096, Text.BAD_ELEMENT_POSITION.of(e.id()));
            check(e.color() == null || !e.isLive() || COLOR.matcher(e.color()).matches(), Text.BAD_COLOR.of(e.id()));
            template(e.isLive() ? e.text() : null, e.id());
            template(e.tooltip(), e.id());
            if (e.isFigure()) {
                // リソースパックのパスになるので、大文字は使えない
                check(e.skin() == null || ID.matcher(e.skin()).matches(), Text.BAD_SKIN.of(e.id()));
                template(e.player(), e.id());
            }
            if (e.isPicture()) {
                check(e.set() != null && KEY.matcher(e.set()).matches(), Text.BAD_PICTURE_SET.of(e.id()));
                check(e.picture() != null && !e.picture().isBlank(), Text.NO_PICTURE.of(e.id()));
                // 最大の画像でも、文字の数と展開後の大きさが際限なく増えないようにする
                check(e.w() <= MAX_PICTURE && e.h() <= MAX_PICTURE, Text.BAD_ELEMENT_SIZE.of(e.id()));
            }
            check(e.list() == null || lists.contains(e.list()), Text.UNKNOWN_LIST.of(e.id(), e.list()));
            check(!e.isLive() || d.list(e.list()).filter(l -> l.rows() > 1 && l.dy() % 9 != 0).isEmpty(),
                Text.BAD_LIST_ROWS.of(e.list()));
            action(e.action(), allowConsole, e.id());
            page(e.action(), lists, e.id());
            if (e.when() != null) {
                check(e.when().type() != null, Text.BAD_CONDITION.of(e.id()));
            }
        }
        for (final Design.Element e : d.elements()) {
            if (e.hoverOf() != null) {
                check(e.type().isBaked() || e.isFigure(), Text.BAD_HOVER_TYPE.of(e.id()));
                check(d.element(e.hoverOf()).filter(t -> t.hoverOf() == null && !t.isLive()).isPresent(),
                    Text.BAD_HOVER_TARGET.of(e.id()));
                check(d.element(e.hoverOf()).filter(t -> Objects.equals(t.list(), e.list())).isPresent(),
                    Text.HOVER_IN_OTHER_LIST.of(e.id()));
            }
        }
        expanded(d.expanded());
        check(d.expanded().elements().stream().filter(Design.Element::isFigure).count() <= MAX_FIGURES, Text.TOO_MANY_FIGURES.of(MAX_FIGURES));
        final Set<String> layerKeys = new HashSet<>(d.skins());
        for (final Design.Layer l : d.layers()) {
            check(l != null && l.key() != null && KEY.matcher(l.key()).matches(), Text.BAD_LAYER_KEY.of());
            check(layerKeys.add(l.key()), Text.DUPLICATE_LAYER_KEY.of());
            check(l.x() >= 0 && l.y() >= 0 && l.w() > 0 && l.h() > 0
                && l.x() <= d.width() - l.w() && l.y() <= d.height() - l.h(), Text.LAYER_OUT_OF_CANVAS.of());
            check(l.element() == null || ids.contains(l.element()), Text.BAD_LAYER_ELEMENT.of());
            check(l.hover() == null || ids.contains(l.hover()), Text.BAD_LAYER_HOVER.of());
            check(l.frames() >= 1 && l.frames() <= MAX_FRAMES && l.frameTicks() >= 1 && l.frameTicks() <= MAX_FRAME_TICKS
                && l.h() * d.scale() * l.frames() <= MAX_STRIP_HEIGHT
                && (long) l.w() * l.h() * d.scale() * d.scale() * l.frames() <= MAX_LAYER_PIXELS,
                Text.BAD_ANIMATION.of(l.key()));
            check(!l.isAnimated() || l.hover() != null, Text.ANIMATION_NEEDS_HOVER.of(l.key()));
        }
        final Set<String> inputKeys = new HashSet<>();
        for (final Design.Input i : d.inputs()) {
            check(i != null && i.key() != null && INPUT_KEY.matcher(i.key()).matches(), Text.BAD_INPUT_KEY.of());
            check(inputKeys.add(i.key()), Text.DUPLICATE_INPUT_KEY.of(i.key()));
            check(i.type() != null, Text.BAD_INPUT_TYPE.of());
            template(i.label(), i.key());
            check(i.width() <= 1024, Text.BAD_INPUT_WIDTH.of());
            switch (i.type()) {
                case OPTION -> {
                    check(!i.options().isEmpty(), Text.NO_OPTIONS.of(i.key()));
                    check(new HashSet<>(i.options()).size() == i.options().size(), Text.DUPLICATE_OPTIONS.of(i.key()));
                }
                case NUMBER -> {
                    check(i.min() < i.max(), Text.BAD_RANGE.of(i.key()));
                    check(i.step() >= 0, Text.BAD_STEP.of(i.key()));
                }
                case TEXT -> check(i.initial().length() <= i.maxLength(),
                    Text.INITIAL_TOO_LONG.of(i.key()));
                default -> {
                }
            }
        }
        for (final Design.Button b : d.buttons()) {
            check(b != null && b.width() <= 1024, Text.BAD_BUTTON_WIDTH.of());
            final Message button = Text.STANDARD_BUTTON.of(b.label());
            template(b.label(), button);
            template(b.tooltip(), button);
            action(b.action(), allowConsole, button);
            page(b.action(), lists, button);
        }
    }

    /** 枠の数だけ並べた後の大きさ。 */
    private static void expanded(final Design d) throws InvalidDesignException {
        check(d.elements().size() <= 512, Text.TOO_MANY_ELEMENTS.of());
        final long pictures = d.elements().stream().filter(e -> e.isFigure() || e.isPicture()).count();
        check(d.layers().size() <= 256 && d.layers().size() + pictures <= MAX_PICTURES, Text.TOO_MANY_LAYERS.of());
        for (final Design.Element e : d.elements()) {
            check(!e.isPicture() || e.x() >= 0 && e.y() >= 0
                && e.x() + e.w() <= d.width() && e.y() + e.h() <= d.height(), Text.PICTURE_OUT_OF_CANVAS.of(e.id()));
        }
        for (final Design.Layer l : d.layers()) {
            check(l.element() == null && l.hover() == null
                || l.x() <= d.width() - l.w() && l.y() <= d.height() - l.h(), Text.LAYER_OUT_OF_CANVAS.of());
        }
    }

    private static void page(final Design.Action a, final Set<String> lists, final Object where)
        throws InvalidDesignException {
        check(a == null || a.type() != ActionType.NEXT && a.type() != ActionType.PREVIOUS || lists.contains(a.value()),
            Text.UNKNOWN_LIST.of(where, a == null ? null : a.value()));
    }

    /** 開くときに初めて失敗しないよう、値を埋めない状態で一度変換してみる。 */
    private static void template(final String text, final Object where) throws InvalidDesignException {
        if (text == null) {
            return;
        }
        check(text.indexOf('§') < 0, Text.LEGACY_CODE.of(where));
        try {
            Template.render(text, token -> null);
        } catch (final RuntimeException e) {
            throw new InvalidDesignException(Text.BAD_MARKUP.of(where, e.getMessage()));
        }
    }

    private static void action(
        final Design.Action a, final boolean allowConsole, final Object where
    ) throws InvalidDesignException {
        if (a == null) {
            return;
        }
        check(a.type() != null, Text.BAD_ACTION_TYPE.of(where));
        check(!a.type().needsValue() || a.value() != null && !a.value().isBlank(), Text.EMPTY_ACTION.of(where));
        check(a.type() != ActionType.OPEN || ID.matcher(a.value()).matches(), Text.BAD_OPEN_TARGET.of(where));
        for (final var arg : a.args().entrySet()) {
            check(KEY.matcher(arg.getKey()).matches() && arg.getValue() != null, Text.BAD_ARG.of(where, arg.getKey()));
        }
        check(a.type() != ActionType.URL || a.value().startsWith("https://") || a.value().startsWith("http://"),
            Text.BAD_URL_SCHEME.of(where));
        check(a.type() != ActionType.URL || Template.url(a.value(), token -> "x") != null,
            Text.BAD_URL.of(where));
        check(allowConsole || a.type() != ActionType.CONSOLE,
            Text.CONSOLE_DISABLED.of(where));
    }

    private static void check(final boolean ok, final Message message) throws InvalidDesignException {
        if (!ok) {
            throw new InvalidDesignException(message);
        }
    }
}
