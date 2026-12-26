package me.f0reach.magicaldialog.core.canvas;

import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;

public final class Conditions {
    private Conditions() {
    }

    public static boolean test(final Design.Condition condition, final RenderContext context) {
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
