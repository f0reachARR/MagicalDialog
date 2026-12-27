package me.f0reach.magicaldialog.core.canvas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.core.figure.FigureSprite;
import me.f0reach.magicaldialog.core.pack.Glyph;
import me.f0reach.magicaldialog.core.pack.PackBuilder;
import me.f0reach.magicaldialog.core.pack.Spaces;
import me.f0reach.magicaldialog.core.text.LiveTextLayout;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;

/**
 * 画像・動的テキスト・クリック領域を、plain_message 1 個分のテキストへ組み立てる。
 *
 * <p>クライアントは各行を中央揃えにし、幅が {@code W - 8} を超えた時点で折り返す。そこで行ごとの送り幅の合計を
 * 固定し、行頭の位置を既知にしている。1 行目だけは合計を 10px 短くして書き始めを 9px に寄せる。こうすると、
 * 左端まで戻った後にキャンバス右端までのグリフを置いても、累計が折り返し幅に収まる。
 */
public final class CanvasComposer {
    public static final int ROW_HEIGHT = 9;
    public static final int PADDING = 4;
    private static final int FIRST_ROW_ORIGIN = 9;
    private static final int FIGURE_ADVANCE = 8;

    private final LiveTextLayout layout;

    public CanvasComposer(final LiveTextLayout layout) {
        this.layout = layout;
    }

    private record PlacedText(int x, LiveTextLayout.Line line, Style style) {
    }

    /**
     * 要素ごとのイベントの作り方。
     *
     * @param click   クリック時の動作。無ければ null を返す
     * @param overlay ホバー表示のタイル列をイベントに包む。シェーダー非対応の相手なら null
     * @param skin    同梱ではないスキンを、要素の指定から決める。決まらなければ null
     */
    public record Interactions(
        BiFunction<Design.Element, RenderContext, ClickEvent<?>> click,
        Function<Component, HoverEvent<?>> overlay,
        BiFunction<Design.Element, RenderContext, Skin> skin
    ) {
        public Interactions(
            final Function<Design.Element, ClickEvent<?>> click, final Function<Component, HoverEvent<?>> overlay
        ) {
            this((element, context) -> click.apply(element), overlay, (element, context) -> null);
        }
    }

    /** 立体で描くスキン。 */
    public record Skin(PlayerHeadObjectContents head, boolean slim) {
    }

    public Component compose(final CompiledDialog dialog, final RenderContext context, final Interactions interactions) {
        final Design design = dialog.design();
        // 表示する要素と、その中で使う値
        final Map<String, RenderContext> visible = new HashMap<>();
        for (final Design.Element element : design.elements()) {
            final RenderContext scope = Conditions.scope(element, context);
            if (scope != null) {
                visible.put(element.id(), scope);
            }
        }
        final int rows = design.rows();
        final List<List<PlacedText>> texts = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            texts.add(new ArrayList<>());
        }
        for (final Design.Element element : design.elements()) {
            if (element.isLive() && visible.containsKey(element.id())) {
                place(design, element,
                    Template.render(element.text() == null ? "" : element.text(), visible.get(element.id())), texts);
            }
        }

        final TextComponent.Builder out = Component.text().color(NamedTextColor.WHITE);
        for (int row = 0; row < rows; row++) {
            final int origin = row == 0 ? FIRST_ROW_ORIGIN : PADDING;
            final Cursor cursor = new Cursor(out, dialog.font(), origin);
            if (row == 0) {
                visible(dialog.layers(), visible).forEach(cursor::glyph);
                pictures(dialog, visible).forEach(cursor::glyph);
                if (interactions.overlay() != null) {
                    figures(dialog, null, visible, interactions).forEach(cursor::figure);
                }
            }
            for (final PlacedText text : texts.get(row)) {
                cursor.text(text);
            }
            if (row == 0) {
                // 重なった領域は後に書いたものが勝つので、要素の重なり順と一致する
                for (final Design.Element element : design.elements()) {
                    final List<Glyph> hits = dialog.hits().get(element.id());
                    if (hits != null && visible.containsKey(element.id())) {
                        cursor.hit(hits, interactions.click().apply(element, visible.get(element.id())),
                            hover(dialog, element, visible, interactions));
                    }
                }
            }
            cursor.finish(design.width() - origin);
            if (row < rows - 1) {
                out.append(Component.newline());
            }
        }
        return out.build();
    }

    private static <T> Stream<T> visible(
        final List<CompiledDialog.Layer<T>> layers, final Map<String, RenderContext> visible
    ) {
        return layers.stream()
            .filter(l -> l.element() == null || visible.containsKey(l.element()))
            .flatMap(l -> l.glyphs().stream());
    }

    private static Stream<Glyph> pictures(final CompiledDialog dialog, final Map<String, RenderContext> visible) {
        return dialog.design().elements().stream()
            .filter(e -> e.isPicture() && visible.containsKey(e.id()))
            .flatMap(e -> dialog.pictures().get(e.id())
                .getOrDefault(Template.plain(e.picture(), visible.get(e.id())), List.of()).stream());
    }

    /** ホバー表示を優先し、使えない相手や中身がない場合は通常のツールチップにする。 */
    private static HoverEvent<?> hover(
        final CompiledDialog dialog, final Design.Element element, final Map<String, RenderContext> visible,
        final Interactions interactions
    ) {
        if (interactions.overlay() != null) {
            final TextComponent.Builder tiles = Component.text();
            visible(dialog.hovers().getOrDefault(element.id(), List.of()), visible)
                .forEach(tile -> tiles.append(Component.text(Character.toString(tile.character()),
                    imageStyle(dialog.font()).color(TextColor.color(tile.color())))));
            figures(dialog, element.id(), visible, interactions).forEach(tiles::append);
            if (!tiles.children().isEmpty()) {
                return interactions.overlay().apply(tiles.build());
            }
        }
        return element.hasTooltip() ? HoverEvent.showText(Template.render(element.tooltip(), visible.get(element.id()))) : null;
    }

    /** @param hoverOf この要素にカーソルが乗っている間だけ出すもの。常に出すものなら null */
    private static Stream<Component> figures(
        final CompiledDialog dialog, final String hoverOf, final Map<String, RenderContext> visible,
        final Interactions interactions
    ) {
        return dialog.design().elements().stream()
            .filter(e -> dialog.figures().containsKey(e.id()) && Objects.equals(e.hoverOf(), hoverOf)
                && visible.containsKey(e.id()))
            // 帽子を含めると四角形が 2 枚になり、同じ立体が二重に描かれる
            .flatMap(e -> Stream.ofNullable(skin(dialog, e, visible.get(e.id()), interactions))
                .map(skin -> Component.object(skin.head().toBuilder().hat(false).build()).style(Style.style(TextColor.color(FigureSprite.HIDDEN))
                    .shadowColor(ShadowColor.shadowColor(dialog.figures().get(e.id()).shadow(skin.slim()))))));
    }

    private static Skin skin(
        final CompiledDialog dialog, final Design.Element e, final RenderContext context,
        final Interactions interactions
    ) {
        if (e.skin() == null) {
            return interactions.skin().apply(e, context);
        }
        final CompiledDialog.PackedSkin packed = dialog.skins().get(e.skin());
        return new Skin(ObjectContents.playerHead().texture(packed.texture()).build(), packed.slim());
    }

    /** 影を消さないと、透明でない画素の影が右下に 1px ずれて描かれる。 */
    private static Style imageStyle(final Key font) {
        return Style.style(NamedTextColor.WHITE, TextDecoration.ITALIC.withState(false))
            .font(font).shadowColor(ShadowColor.none());
    }

    private void place(
        final Design design, final Design.Element e, final Component text, final List<List<PlacedText>> rows
    ) {
        final int left = Math.max(PADDING, e.x());
        final int right = Math.min(design.width() - PADDING, e.x() + e.w());
        if (right <= left) {
            return;
        }
        final int firstRow = Math.floorDiv(e.y() - PADDING + ROW_HEIGHT / 2, ROW_HEIGHT);
        final int maxLines = Math.max(1, e.h() / ROW_HEIGHT);
        Style style = Style.style(TextColor.fromHexString(e.color() == null ? "#ffffff" : e.color()))
            .font(PackBuilder.TEXT_FONT);
        if (e.shadow() != null && !e.shadow()) {
            style = style.shadowColor(ShadowColor.none());
        }
        final List<LiveTextLayout.Line> lines = layout.layout(text, right - left, maxLines);
        for (int i = 0; i < lines.size(); i++) {
            final int row = firstRow + i;
            if (row < 0 || row >= rows.size()) {
                continue;
            }
            final LiveTextLayout.Line line = lines.get(i);
            final int free = (right - left) * 2 - line.halfWidth();
            final int offset = switch (e.align() == null ? "left" : e.align()) {
                case "center" -> free / 4;
                case "right" -> free / 2;
                default -> 0;
            };
            rows.get(row).add(new PlacedText(left + offset, line, style));
        }
    }

    /** 半ピクセル単位で現在位置を追い、同じ書式の文字をまとめて出力する。 */
    private static final class Cursor {
        private final TextComponent.Builder out;
        private final Style style;
        private final StringBuilder pending = new StringBuilder();
        private int position;

        private Cursor(final TextComponent.Builder out, final Key font, final int origin) {
            this.out = out;
            this.style = imageStyle(font);
            this.position = origin * 2;
        }

        private void moveTo(final int x) {
            pending.append(Spaces.move(x * 2 - position));
            position = x * 2;
        }

        private void glyph(final Glyph glyph) {
            moveTo(glyph.x());
            pending.appendCodePoint(glyph.character());
            position += glyph.advance() * 2;
        }

        /** 描く場所はシェーダーが決めるので、折り返しを招かない行頭に置く。 */
        private void figure(final Component figure) {
            moveTo(FIRST_ROW_ORIGIN);
            flush();
            out.append(figure);
            position += FIGURE_ADVANCE * 2;
        }

        private void text(final PlacedText text) {
            moveTo(text.x());
            flush();
            out.append(Component.text().style(text.style()).append(text.line().text()));
            position += text.line().halfWidth();
        }

        private void hit(final List<Glyph> glyphs, final ClickEvent<?> click, final HoverEvent<?> hover) {
            for (final Glyph glyph : glyphs) {
                moveTo(glyph.x());
                flush();
                out.append(Component.text(
                    Character.toString(glyph.character()), style.clickEvent(click).hoverEvent(hover)));
                position += glyph.advance() * 2;
            }
        }

        private void finish(final int x) {
            moveTo(x);
            flush();
        }

        private void flush() {
            if (!pending.isEmpty()) {
                out.append(Component.text(pending.toString(), style));
                pending.setLength(0);
            }
        }
    }
}
