package dev.f0reach.magicaldialog.render;

import dev.f0reach.magicaldialog.design.Design;

public final class Conditions {
    private Conditions() {
    }

    public static boolean test(final Design.Condition condition, final Values values) {
        if (condition == null) {
            return true;
        }
        final String left = condition.left() == null ? "" : condition.left();
        final String right = condition.right() == null ? "" : condition.right();
        return switch (condition.type()) {
            case "permission" -> values.player().hasPermission(left);
            case "equals" -> Template.plain(left, values).equals(Template.plain(right, values));
            case "notEquals" -> !Template.plain(left, values).equals(Template.plain(right, values));
            default -> false;
        };
    }
}
