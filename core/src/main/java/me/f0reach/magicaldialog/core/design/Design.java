package me.f0reach.magicaldialog.core.design;

import java.util.ArrayList;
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
import java.util.stream.IntStream;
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
    List<Layer> layers,
    List<Grid> lists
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
        lists = lists == null ? List.of() : List.copyOf(lists);
    }

    public Design(
        final int format, final String id, final String title, final int width, final int height, final int scale,
        final Boolean closeOnEscape, final List<Element> elements, final List<Input> inputs,
        final List<Button> buttons, final int buttonColumns, final List<Layer> layers
    ) {
        this(format, id, title, width, height, scale, closeOnEscape, elements, inputs, buttons, buttonColumns,
            layers, null);
    }

    public Optional<Grid> list(final String key) {
        return lists.stream().filter(l -> l.key().equals(key)).findFirst();
    }

    /**
     * 一覧の要素と画像を、枠の数だけ並べたデザイン。以降の処理は、ただの要素として扱える。
     * 枠に入れるものがあるかは開くときに決まるので、どの枠かは {@link Element#cell()} に残す。
     */
    public Design expanded() {
        if (lists.isEmpty() || elements.stream().anyMatch(e -> e.cell() != null)) {
            return this;
        }
        final List<Element> outElements = new ArrayList<>();
        for (final Element e : elements) {
            list(e.list()).ifPresentOrElse(
                grid -> grid.cells().forEach(cell -> outElements.add(e.at(grid, cell))), () -> outElements.add(e));
        }
        final List<Layer> outLayers = new ArrayList<>();
        for (final Layer l : layers) {
            Optional.ofNullable(l.element() != null ? l.element() : l.hover()).flatMap(this::element)
                .flatMap(e -> list(e.list())).ifPresentOrElse(
                    grid -> grid.cells().forEach(cell -> outLayers.add(l.at(grid, cell))), () -> outLayers.add(l));
        }
        return new Design(format, id, title, width, height, scale, closeOnEscape, outElements, inputs, buttons,
            buttonColumns, outLayers, lists);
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
     * 同じ形の枠を縦横に並べた一覧。中身は、開くときに他のプラグインから受け取る。
     *
     * @param dx 隣の列までの距離
     * @param dy 次の行までの距離
     */
    public record Grid(String key, int columns, int rows, int dx, int dy) {
        public int size() {
            return columns * rows;
        }

        List<Cell> cells() {
            return IntStream.range(0, size()).mapToObj(i -> new Cell(key, i)).toList();
        }

        private int x(final Cell cell) {
            return cell.index() % columns * dx;
        }

        private int y(final Cell cell) {
            return cell.index() / columns * dy;
        }
    }

    /** 一覧の何番目の枠か。左上から右へ数える。 */
    public record Cell(String list, int index) {
        /** 要素の ID に使えない文字でつなぐので、他の ID と重ならない。 */
        private String id(final String element) {
            return element == null ? null : element + "~" + index;
        }
    }

    /**
     * @param hoverOf この ID の要素にカーソルが乗っている間だけ表示する。常に表示するなら null
     * @param skin    立体で描く同梱のスキンのキー。無ければ player のスキンを使う
     * @param player  スキンを使うプレイヤーの名前。テンプレート。これも無ければ、開いた本人
     * @param spin    立体を回すか
     * @param list    この名前の一覧の枠ごとに繰り返す。繰り返さないなら null
     * @param set     プラグインが登録した画像の組の名前
     * @param picture 組の中の、どの画像を出すか。テンプレート
     * @param cell    {@link #expanded()} が入れる、どの枠のものか。一覧の外なら null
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
        Boolean spin,
        String list,
        String set,
        String picture,
        Cell cell
    ) {
        public Element(
            final String id, final ElementType type, final int x, final int y, final int w, final int h,
            final String text, final String color, final String align, final Boolean shadow, final Action action,
            final String tooltip, final Condition when, final String hoverOf
        ) {
            this(id, type, x, y, w, h, text, color, align, shadow, action, tooltip, when, hoverOf, null, null, null,
                null, null, null, null);
        }

        private Element at(final Grid grid, final Cell to) {
            return new Element(to.id(id), type, x + grid.x(to), y + grid.y(to), w, h, text, color, align, shadow,
                action, tooltip, when, to.id(hoverOf), skin, player, spin, list, set, picture, to);
        }

        /** 開く人や一覧の中身によっては出ない要素か。 */
        public boolean isConditional() {
            return when != null || cell != null;
        }

        public boolean isPicture() {
            return type == ElementType.PICTURE;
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

        private Layer at(final Grid grid, final Cell to) {
            return new Layer(key, x + grid.x(to), y + grid.y(to), w, h, to.id(element), to.id(hover), frames, frameTicks);
        }

        public boolean isAnimated() {
            return frames > 1;
        }
    }
}
