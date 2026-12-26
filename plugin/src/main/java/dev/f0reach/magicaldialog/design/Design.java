package dev.f0reach.magicaldialog.design;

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

    public Optional<Element> element(final String elementId) {
        return elements.stream().filter(e -> e.id().equals(elementId)).findFirst();
    }

    /** type: box / image / live / hotspot。box と image はブラウザで画像に焼かれている。 */
    public record Element(
        String id,
        String type,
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
        Condition when
    ) {
        public boolean isLive() {
            return "live".equals(type);
        }

        public boolean isClickable() {
            return action != null && !"none".equals(action.type()) || tooltip != null && !tooltip.isBlank();
        }
    }

    /** type: none / command / console / open / close / url / copy / event */
    public record Action(String type, String value, boolean close) {
    }

    /** type: permission / equals / notEquals */
    public record Condition(String type, String left, String right) {
    }

    /** type: text / boolean / number / option */
    public record Input(
        String key,
        String type,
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
        public Input {
            label = label == null ? "" : label;
            initial = initial == null ? "" : initial;
            width = width <= 0 ? 200 : width;
            options = options == null ? List.of() : List.copyOf(options);
        }
    }

    public record Button(String label, String tooltip, int width, Action action) {
        public Button {
            label = label == null ? "" : label;
            width = width <= 0 ? 150 : width;
        }
    }

    /** 焼き込み済みの画像 1 枚。element があれば、その要素の表示条件に従う。 */
    public record Layer(String key, int x, int y, int w, int h, String element) {
    }
}
