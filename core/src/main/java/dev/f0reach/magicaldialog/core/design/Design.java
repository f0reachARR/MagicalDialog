package dev.f0reach.magicaldialog.core.design;

import java.util.List;
import java.util.Optional;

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

    /** @param hoverOf この ID の要素にカーソルが乗っている間だけ表示する。常に表示するなら null */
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
        String hoverOf
    ) {
        public boolean isLive() {
            return type == ElementType.LIVE;
        }

        public boolean hasAction() {
            return action != null && action.type() != ActionType.NONE;
        }

        public boolean hasTooltip() {
            return tooltip != null && !tooltip.isBlank();
        }
    }

    public record Action(ActionType type, String value, boolean close) {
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
     */
    public record Layer(String key, int x, int y, int w, int h, String element, String hover) {
    }
}
