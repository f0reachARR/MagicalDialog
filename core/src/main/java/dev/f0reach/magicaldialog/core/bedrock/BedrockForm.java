package dev.f0reach.magicaldialog.core.bedrock;

import dev.f0reach.magicaldialog.core.canvas.Conditions;
import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.core.text.RenderContext;
import dev.f0reach.magicaldialog.core.text.Template;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * 統合版のフォームで送る内容。パック側の定義と番号を共有する。
 *
 * <p>どの画面を出すか、どの要素を見せるかは、タイトルの先頭に置いた書式コードの列で伝える。
 * 書式コードは表示されないので、パックが当たっていない相手には普通のフォームに見える。
 *
 * @param marker      画面を見分ける目印。内容が変わると変わるため、古いパックの相手は標準の見た目に戻る
 * @param buttons     押せる要素。フォームのボタン番号の順
 * @param live        動的テキスト。ボタンの後ろに、同じくボタンとして並べる
 * @param conditional 表示条件を持つ要素
 */
public record BedrockForm(
    Design design,
    String marker,
    List<Design.Element> buttons,
    List<Design.Element> live,
    List<Design.Element> conditional
) {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final String RESET = "§r";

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
            if (Conditions.test(conditional.get(i).when(), context)) {
                out.append(visible(i));
            }
        }
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).id().equals(selected)) {
                out.append(selected(i));
            }
        }
        return out.append(RESET).append(design.title().isBlank() ? design.id() : design.title()).toString();
    }

    /**
     * フォームに並べる文字。並び順がパック側の collection_index と一致する。
     * 番号がずれないよう数は変えず、表示条件を満たさない要素は空にする。中身を送ると、標準の見た目の相手に見えてしまう。
     */
    public List<String> entries(final RenderContext context) {
        final List<String> out = new ArrayList<>();
        for (final Design.Element element : buttons) {
            out.add(Conditions.test(element.when(), context) ? label(element) : "");
        }
        for (final Design.Element element : live) {
            out.add(Conditions.test(element.when(), context)
                ? LEGACY.serialize(named(Template.render(element.text() == null ? "" : element.text(), context)))
                : "");
        }
        return out;
    }

    /** 統合版の書式コードは決まった色しか表せないので、近い色に置き換える。 */
    private static Component named(final Component component) {
        final TextColor color = component.color();
        return component.color(color == null ? null : NamedTextColor.nearestTo(color))
            .children(component.children().stream().map(BedrockForm::named).toList());
    }

    private static String label(final Design.Element element) {
        if (element.text() != null && !element.text().isBlank()) {
            return element.text();
        }
        return element.hasTooltip() ? element.tooltip() : element.id();
    }
}
