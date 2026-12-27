package me.f0reach.magicaldialog.dialog;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import me.f0reach.magicaldialog.api.DialogClick;
import me.f0reach.magicaldialog.api.DialogView;
import me.f0reach.magicaldialog.api.ItemList;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.integration.Bound;
import org.bukkit.entity.Player;

/**
 * 1 回の表示に使う値。押されたときも、作り直さずに同じものを使う。
 *
 * @param args  {@code {arg:名前}} の値
 * @param lists 一覧の名前ごとの、今のページ
 */
public record Contents(Map<String, String> args, Map<String, Page<?>> lists) {
    /** 開くときにページを指定する引数の、一覧の名前の前に付くもの。 */
    private static final String PAGE_ARG = "page-";

    /** @param number 1 から数えたページ */
    public record Page<T>(ItemList<T> list, List<T> items, List<Map<String, String>> values, int number, int count,
        int total) {
        private static <T> Page<T> of(
            final ItemList<T> list, final DialogView view, final Design.Grid grid, final int wanted
        ) {
            final List<T> all = list.items(view);
            final int count = Math.max(1, Math.ceilDiv(all.size(), grid.size()));
            final int number = Math.clamp(wanted, 1, count);
            final int from = (number - 1) * grid.size();
            final List<T> items = all.subList(from, Math.min(all.size(), from + grid.size()));
            return new Page<>(list, items, items.stream().map(list::values).toList(), number, count, all.size());
        }

        private Consumer<DialogClick> handler(final int index, final String action) {
            final var handler = list.handler(action);
            return handler == null ? null : click -> handler.accept(click, items.get(index));
        }
    }

    private record View(Player player, String dialogId, Map<String, String> args) implements DialogView {
    }

    /**
     * 他のプラグインの処理を呼ぶので、例外が出ることがある。
     *
     * @param bound なければ null
     * @param pages 一覧の名前ごとの、出したいページ。なければ 1 ページ目
     */
    static Contents of(
        final Player player, final Design design, final Map<String, String> args, final Bound bound,
        final Map<String, Integer> pages
    ) {
        if (bound == null) {
            return new Contents(Map.copyOf(args), Map.of());
        }
        final DialogView view = new View(player, design.id(), Map.copyOf(args));
        final Map<String, String> all = new HashMap<>(args);
        all.putAll(bound.behavior().args(view));
        final Map<String, Page<?>> lists = new HashMap<>();
        for (final Design.Grid grid : design.lists()) {
            final ItemList<?> list = bound.behavior().lists().get(grid.key());
            if (list != null) {
                lists.put(grid.key(), Page.of(list, view, grid,
                    pages.getOrDefault(grid.key(), 1)));
            }
        }
        return new Contents(Map.copyOf(all), Map.copyOf(lists));
    }

    /** 引数のうち、このダイアログの一覧の開始ページを指定するもの。引き継がれると後の画面にも効くので、最初の表示だけに使う。 */
    static Map<String, Integer> startPages(final Design design, final Map<String, String> args) {
        final Map<String, Integer> out = new HashMap<>();
        for (final Design.Grid grid : design.lists()) {
            final String page = args.get(PAGE_ARG + grid.key());
            if (page != null) {
                out.put(grid.key(), number(page));
            }
        }
        return out;
    }

    static Map<String, String> withoutPages(final Design design, final Map<String, String> args) {
        final Map<String, String> out = new HashMap<>(args);
        design.lists().forEach(grid -> out.remove(PAGE_ARG + grid.key()));
        return out;
    }

    private static int number(final String text) {
        try {
            return Integer.parseInt(text);
        } catch (final NumberFormatException e) {
            return 1;
        }
    }

    /** 一覧の枠に入っている値。空の枠なら null */
    public Map<String, String> item(final String list, final int index) {
        final Page<?> page = lists.get(list);
        return page == null || index >= page.values().size() ? null : page.values().get(index);
    }

    /** なければ null */
    Consumer<DialogClick> itemHandler(final Design.Cell cell, final String action) {
        return cell == null ? null : lists.get(cell.list()).handler(cell.index(), action);
    }

    Map<String, Integer> pages() {
        final Map<String, Integer> out = new HashMap<>();
        lists.forEach((name, page) -> out.put(name, page.number()));
        return out;
    }
}
