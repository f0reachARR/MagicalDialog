package me.f0reach.magicaldialog.core.design;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import me.f0reach.magicaldialog.core.text.Template;

/**
 * デザイナーが保存する design.json のうち、サーバーが使う部分。
 * 画像の原本やフォントなどエディター専用の項目は読み飛ばす。
 */
public record Design(
    int format,
    String id,
    String title,
    int width,
    int height,
    int scale,
    Boolean closeOnEscape,
    List<Element> elements,
    List<Input> inputs,
    List<Button> buttons,
    int buttonColumns,
    List<Layer> layers
) {
    public static final int FORMAT = 1;
    private static final int SPACING = 10;

    public Design {
        title = title == null ? "" : title;
        closeOnEscape = closeOnEscape == null || closeOnEscape;
        elements = elements == null ? List.of() : List.copyOf(elements);
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
        buttons = buttons == null ? List.of() : List.copyOf(buttons);
        buttonColumns = buttonColumns <= 0 ? 2 : buttonColumns;
        layers = layers == null ? List.of() : List.copyOf(layers);
    }

    /** 立体で描く同梱のスキンのキー。同じスキンを使い回していれば 1 つだけ返す。 */
    public Set<String> skins() {
        return elements.stream().filter(e -> e.isFigure() && e.skin() != null).map(Element::skin)
            .collect(Collectors.toCollection(TreeSet::new));
    }

    /** キャンバスの行数。1 行 9px と上下 4px の余白でウィジェットの高さが決まる。 */
    public int rows() {
        return (height - 8) / 9;
    }

    /** 標準の入力欄とボタンまで含めた、スクロール領域の中身の高さ。 */
    public int contentHeight() {
        final int buttonRows = Math.ceilDiv(buttons.size(), buttonColumns);
        return height
            + inputs.stream().mapToInt(i -> SPACING + i.height()).sum()
            + SPACING + Math.max(0, buttonRows * 22 - 2);
    }

    public Optional<Element> element(final String elementId) {
        return elements.stream().filter(e -> e.id().equals(elementId)).findFirst();
    }

    /** 他の要素にカーソルが乗ったときだけ表示する要素が、この要素を指しているか。 */
    public boolean isHoverTarget(final Element element) {
        return elements.stream().anyMatch(e -> element.id().equals(e.hoverOf()));
    }

    /**
     * @param hoverOf この ID の要素にカーソルが乗っている間だけ表示する。常に表示するなら null
     * @param skin    立体で描く同梱のスキンのキー。無ければ player のスキンを使う
     * @param player  スキンを使うプレイヤーの名前。テンプレート。これも無ければ、開いた本人
     * @param spin    立体を回すか
     */
    public record Element(
        String id,
        ElementType type,
        int x,
        int y,
        int w,
        int h,
        String text,
        String color,
        String align,
        Boolean shadow,
        Action action,
        String tooltip,
        Condition when,
        String hoverOf,
        String skin,
        String player,
        Boolean spin
    ) {
        public Element(
            final String id, final ElementType type, final int x, final int y, final int w, final int h,
            final String text, final String color, final String align, final Boolean shadow, final Action action,
            final String tooltip, final Condition when, final String hoverOf
        ) {
            this(id, type, x, y, w, h, text, color, align, shadow, action, tooltip, when, hoverOf, null, null, null);
        }

        public boolean isLive() {
            return type == ElementType.LIVE;
        }

        public boolean isFigure() {
            return type == ElementType.FIGURE;
        }

        public boolean isSpinning() {
            return Boolean.TRUE.equals(spin);
        }

        /** 開いた本人のスキンを使うか。 */
        public boolean isViewer() {
            return isFigure() && skin == null && (player == null || player.isBlank());
        }

        public boolean hasAction() {
            return action != null && action.type() != ActionType.NONE;
        }

        public boolean hasTooltip() {
            return tooltip != null && !tooltip.isBlank();
        }
    }

    /** @param args 別のダイアログを開くときに渡す引数。値はテンプレート */
    public record Action(ActionType type, String value, boolean close, Map<String, String> args) {
        /** 開くたびに自分自身へ継ぎ足すデザインでも、際限なく伸びないようにする。 */
        private static final int MAX_ARG_LENGTH = 1024;

        public Action {
            // 並びが変わると統合版のパックが別物になるので、名前順に固定する
            args = args == null ? Map.of() : Collections.unmodifiableMap(new TreeMap<>(args));
        }

        public Action(final ActionType type, final String value, final boolean close) {
            this(type, value, close, null);
        }

        /** 今の引数を引き継ぎ、同じ名前のものだけ置き換える。 */
        public Map<String, String> passedArgs(
            final Map<String, String> current, final UnaryOperator<String> resolver
        ) {
            final Map<String, String> out = new HashMap<>(current);
            args.forEach((name, template) -> {
                final String value = Template.plain(template, resolver);
                out.put(name, value.length() > MAX_ARG_LENGTH ? value.substring(0, MAX_ARG_LENGTH) : value);
            });
            return out;
        }
    }

    public record Condition(ConditionType type, String left, String right) {
        public Condition {
            left = left == null ? "" : left;
            right = right == null ? "" : right;
        }
    }

    public record Input(
        String key,
        InputType type,
        String label,
        int width,
        String initial,
        int maxLength,
        int lines,
        float min,
        float max,
        float step,
        List<String> options
    ) {
        private static final int DEFAULT_MAX_LENGTH = 32;

        public Input {
            label = label == null ? "" : label;
            initial = initial == null ? "" : initial;
            width = width <= 0 ? 200 : width;
            maxLength = maxLength <= 0 ? DEFAULT_MAX_LENGTH : maxLength;
            options = options == null ? List.of() : List.copyOf(options);
        }

        /** クライアントでの高さ。 */
        int height() {
            final int labelHeight = type == InputType.TEXT && !label.isBlank() ? 13 : 0;
            return labelHeight + switch (type) {
                case TEXT -> lines > 1 ? Math.min(9 * lines + 8, 512) : 20;
                case BOOLEAN -> 17;
                case NUMBER, OPTION -> 20;
            };
        }
    }

    public record Button(String label, String tooltip, int width, Action action) {
        public Button {
            label = label == null ? "" : label;
            width = width <= 0 ? 150 : width;
        }
    }

    /**
     * 焼き込み済みの画像 1 枚。
     *
     * @param element この要素の表示条件に従う。無条件なら null
     * @param hover   この要素にカーソルが乗っている間だけ表示する。常に表示するなら null
     * @param frames  コマ数。2 以上なら、画像は高さ h のコマを縦に並べたもの
     * @param frameTicks 1 コマを見せるティック数
     */
    public record Layer(
        String key, int x, int y, int w, int h, String element, String hover, int frames, int frameTicks
    ) {
        public Layer {
            frames = frames == 0 ? 1 : frames;
            frameTicks = frameTicks == 0 ? 2 : frameTicks;
        }

        public Layer(
            final String key, final int x, final int y, final int w, final int h,
            final String element, final String hover
        ) {
            this(key, x, y, w, h, element, hover, 1, 0);
        }

        public boolean isAnimated() {
            return frames > 1;
        }
    }
}
