package me.f0reach.magicaldialog.core.canvas;

import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;

public final class Conditions {
    private Conditions() {
    }

    /** 要素の中で使う値。空の枠にあるか、表示条件を満たさなければ null */
    public static RenderContext scope(final Design.Element element, final RenderContext context) {
        final Design.Cell cell = element.cell();
        final RenderContext scope = cell == null ? context : context.cell(cell.list(), cell.index());
        return scope != null && test(element.when(), scope) ? scope : null;
    }

    private static boolean test(final Design.Condition condition, final RenderContext context) {
        if (condition == null) {
            return true;
        }
        return switch (condition.type()) {
            case PERMISSION -> context.hasPermission(condition.left());
            case EQUALS -> same(condition, context);
            case NOT_EQUALS -> !same(condition, context);
        };
    }

    private static boolean same(final Design.Condition condition, final RenderContext context) {
        return Template.plain(condition.left(), context).equals(Template.plain(condition.right(), context));
    }
}
