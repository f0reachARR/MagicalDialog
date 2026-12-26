package dev.f0reach.magicaldialog.render;

import dev.f0reach.magicaldialog.design.Design;
import dev.f0reach.magicaldialog.pack.CompiledDialog;
import dev.f0reach.magicaldialog.pack.PackBuilder;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;

/** 組み立てたキャンバスを、Paper の {@link Dialog} に包む。 */
public final class DialogFactory {
    public static final Key CLICK = Key.key(PackBuilder.NAMESPACE, "click");
    /** 入力欄のキーは英字で始まるため、送信値と衝突しない。 */
    public static final String SESSION_KEY = "_s";
    public static final String TARGET_KEY = "_t";
    public static final String BUTTON_PREFIX = "button.";

    private final CanvasComposer composer;

    public DialogFactory(final CanvasComposer composer) {
        this.composer = composer;
    }

    public Dialog create(final CompiledDialog compiled, final String session, final Values values) {
        final Design design = compiled.design();
        final Component canvas = composer.compose(
            compiled,
            element -> Conditions.test(element.when(), values),
            text -> Template.render(text, values),
            element -> click(element.action(), session, element.id(), values)
        );
        final List<DialogInput> inputs = design.inputs().stream().map(i -> input(i, values)).toList();
        final List<ActionButton> buttons = new ArrayList<>();
        for (int i = 0; i < design.buttons().size(); i++) {
            buttons.add(button(design.buttons().get(i), session, BUTTON_PREFIX + i, values));
        }
        final DialogBase base = DialogBase.builder(Component.empty())
            .externalTitle(Component.text(design.title().isBlank() ? design.id() : design.title()))
            .canCloseWithEscape(design.closeOnEscape())
            .pause(false)
            // 画面を閉じるかどうかはサーバーが決める。次のダイアログへ切り替えるときのちらつきも防げる。
            .afterAction(DialogBase.DialogAfterAction.NONE)
            .body(List.of(DialogBody.plainMessage(canvas, design.width())))
            .inputs(inputs)
            .build();
        // notice や multi_action は標準ボタンが必須なので、ボタンのない画面は空の一覧ダイアログで作る
        final DialogType type = buttons.isEmpty()
            ? DialogType.dialogList(RegistrySet.valueSet(RegistryKey.DIALOG, List.of())).build()
            : DialogType.multiAction(buttons, null, design.buttonColumns());
        return Dialog.create(factory -> factory.empty().base(base).type(type));
    }

    private static ClickEvent<?> click(
        final Design.Action action, final String session, final String target, final Values values
    ) {
        if (action == null) {
            return null;
        }
        return switch (action.type()) {
            case "none" -> null;
            case "url" -> ClickEvent.openUrl(Template.plain(action.value(), values));
            case "copy" -> ClickEvent.copyToClipboard(Template.plain(action.value(), values));
            default -> ClickEvent.custom(CLICK, payload(session, target));
        };
    }

    private static ActionButton button(
        final Design.Button button, final String session, final String target, final Values values
    ) {
        final DialogAction action;
        if (button.action() == null || button.action().type().equals("none")) {
            action = null;
        } else {
            action = switch (button.action().type()) {
                case "url", "copy" -> DialogAction.staticAction(click(button.action(), session, target, values));
                default -> DialogAction.customClick(CLICK, payload(session, target));
            };
        }
        final Component tooltip = button.tooltip() == null || button.tooltip().isBlank()
            ? null
            : Template.render(button.tooltip(), values);
        return ActionButton.create(Template.render(button.label(), values), tooltip, button.width(), action);
    }

    /** session は 16 進数、target は検証済みの ID なので、エスケープは要らない。 */
    private static BinaryTagHolder payload(final String session, final String target) {
        return BinaryTagHolder.binaryTagHolder(
            "{" + SESSION_KEY + ":\"" + session + "\"," + TARGET_KEY + ":\"" + target + "\"}");
    }

    private static DialogInput input(final Design.Input input, final Values values) {
        final Component label = Template.render(input.label(), values);
        return switch (input.type()) {
            case "boolean" -> DialogInput.bool(input.key(), label)
                .initial(Boolean.parseBoolean(input.initial())).build();
            case "number" -> {
                final var builder = DialogInput.numberRange(input.key(), label, input.min(), input.max())
                    .width(input.width());
                if (input.step() > 0) {
                    builder.step(input.step());
                }
                yield builder.build();
            }
            case "option" -> DialogInput.singleOption(input.key(), label, input.options().stream()
                    .map(o -> SingleOptionDialogInput.OptionEntry.create(
                        o, Component.text(o), o.equals(input.initial())))
                    .toList())
                .width(input.width()).build();
            default -> {
                final var builder = DialogInput.text(input.key(), label)
                    .width(input.width())
                    .labelVisible(!input.label().isBlank())
                    .maxLength(input.maxLength() <= 0 ? 32 : input.maxLength())
                    .initial(input.initial());
                if (input.lines() > 1) {
                    builder.multiline(TextDialogInput.MultilineOptions.create(input.lines(), null));
                }
                yield builder.build();
            }
        };
    }
}
