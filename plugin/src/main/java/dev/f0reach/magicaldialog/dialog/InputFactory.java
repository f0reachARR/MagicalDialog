package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.core.text.RenderContext;
import dev.f0reach.magicaldialog.core.text.Template;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import net.kyori.adventure.text.Component;

/** デザインの入力欄を、Paper の入力欄に変換する。 */
final class InputFactory {
    private InputFactory() {
    }

    static DialogInput create(final Design.Input input, final RenderContext context) {
        final Component label = Template.render(input.label(), context);
        return switch (input.type()) {
            case BOOLEAN -> DialogInput.bool(input.key(), label)
                .initial(Boolean.parseBoolean(input.initial())).build();
            case NUMBER -> number(input, label);
            case OPTION -> DialogInput.singleOption(input.key(), label, input.options().stream()
                    .map(o -> SingleOptionDialogInput.OptionEntry.create(
                        o, Component.text(o), o.equals(input.initial())))
                    .toList())
                .width(input.width()).build();
            case TEXT -> text(input, label);
        };
    }

    private static DialogInput number(final Design.Input input, final Component label) {
        final var builder = DialogInput.numberRange(input.key(), label, input.min(), input.max()).width(input.width());
        if (input.step() > 0) {
            builder.step(input.step());
        }
        return builder.build();
    }

    private static DialogInput text(final Design.Input input, final Component label) {
        final var builder = DialogInput.text(input.key(), label)
            .width(input.width())
            .labelVisible(!input.label().isBlank())
            .maxLength(input.maxLength())
            .initial(input.initial());
        if (input.lines() > 1) {
            builder.multiline(TextDialogInput.MultilineOptions.create(input.lines(), null));
        }
        return builder.build();
    }
}
