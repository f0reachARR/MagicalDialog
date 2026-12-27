package me.f0reach.magicaldialog.core.bedrock;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import me.f0reach.magicaldialog.core.canvas.Conditions;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.figure.SkinImage;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;

/**
 * 統合版のフォームで送る内容。パック側の定義と番号を共有する。
 *
 * <p>どの画面を出すか、どの要素を見せるかは、タイトルの先頭に置いた書式コードの列で伝える。
 * 書式コードは表示されないので、パックが当たっていない相手には普通のフォームに見える。
 *
 * @param marker      画面を見分ける目印。内容が変わると変わるため、古いパックの相手は標準の見た目に戻る
 * @param buttons     押せる要素。フォームのボタン番号の順
 * @param live        動的テキスト。ボタンの後ろに、同じくボタンとして並べる
 * @param figures     スキンが人によって変わる立体。動的テキストの後ろに、画像付きのボタンとして並べる
 * @param pictures    開くたびに絵が決まる要素。立体の後ろに、画像付きのボタンとして並べる
 * @param textures    pictures の要素 ID と画像の名前ごとの、パック内の場所
 * @param conditional 出ないことがある要素。同じ条件のものは 1 つにまとめてある
 */
public record BedrockForm(
    Design design,
    String marker,
    List<Design.Element> buttons,
    List<Design.Element> live,
    List<Figure> figures,
    List<Design.Element> pictures,
    Map<String, Map<String, String>> textures,
    List<Design.Element> conditional
) {
    /** 立体 1 つ。スキンが決まってから描く。 */
    public record Figure(Design.Element element, Design.Layer layer, int scale) {
        public byte[] png(final SkinImage skin) throws IOException {
            return BedrockPackBuilder.strip(skin, layer, scale);
        }

        /** 同じスキンなら同じ絵になるかを見分けるための、大きさとコマ数。 */
        public String size() {
            return layer.w() + "x" + layer.h() + "x" + scale + "x" + layer.frames();
        }
    }

    static String marker(final int hash) {
        return "§m§d" + codes(HexFormat.of().toHexDigits(hash));
    }

    /** 表示条件を満たす要素の印。 */
    static String visible(final int conditional) {
        return "§p" + codes(HexFormat.of().toHexDigits((short) conditional));
    }

    /** 押した後も説明を出したままにする要素の印。 */
    static String selected(final int button) {
        return "§q" + codes(HexFormat.of().toHexDigits((short) button));
    }

    private static String codes(final String hex) {
        return hex.replaceAll(".", "§$0");
    }

    /** @param selected 説明を出したままにする要素の ID。無ければ null */
    public String title(final RenderContext context, final String selected) {
        final StringBuilder out = new StringBuilder(marker);
        for (int i = 0; i < conditional.size(); i++) {
            if (Conditions.scope(conditional.get(i), context) != null) {
                out.append(visible(i));
            }
        }
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).id().equals(selected)) {
                out.append(selected(i));
            }
        }
        return out.append(BedrockText.RESET).append(design.title().isBlank() ? design.id() : design.title()).toString();
    }

    /** pictures の順に並ぶ、パック内の画像の場所。出すものがなければ空。 */
    public List<String> pictures(final RenderContext context) {
        return pictures.stream().map(e -> {
            final RenderContext scope = Conditions.scope(e, context);
            return scope == null ? "" : textures.get(e.id()).getOrDefault(Template.plain(e.picture(), scope), "");
        }).toList();
    }

    /**
     * フォームに並べる文字。立体と画像の分は含まない。並び順がパック側の collection_index と一致する。
     * 番号がずれないよう数は変えず、表示条件を満たさない要素は空にする。中身を送ると、標準の見た目の相手に見えてしまう。
     */
    public List<String> entries(final RenderContext context) {
        final List<String> out = new ArrayList<>();
        for (final Design.Element element : buttons) {
            final RenderContext scope = Conditions.scope(element, context);
            out.add(scope == null ? "" : label(element, scope));
        }
        for (final Design.Element element : live) {
            final RenderContext scope = Conditions.scope(element, context);
            out.add(scope == null ? ""
                : BedrockText.of(Template.render(element.text() == null ? "" : element.text(), scope)));
        }
        return out;
    }

    private static String label(final Design.Element element, final RenderContext context) {
        if (element.text() != null && !element.text().isBlank()) {
            return element.text();
        }
        return element.hasTooltip()
            ? BedrockText.of(Template.render(element.tooltip(), context)) : element.id();
    }
}
