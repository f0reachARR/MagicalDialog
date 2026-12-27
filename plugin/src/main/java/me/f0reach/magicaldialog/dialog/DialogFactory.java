package me.f0reach.magicaldialog.dialog;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;

/** 組み立てたキャンバスを、Paper の {@link Dialog} に包む。 */
public final class DialogFactory {
    private final CanvasComposer composer;

    public DialogFactory(final CanvasComposer composer) {
        this.composer = composer;
    }

    /** @param overlay ホバー表示の包み方。使えない相手なら null */
    Component canvas(
        final Session session, final RenderContext context, final Player player,
        final Function<Component, HoverEvent<?>> overlay
    ) {
        return composer.compose(session.dialog(), context, new CanvasComposer.Interactions(
            (element, scope) -> click(element.action(), new ClickPayload(session.token(), element.id()), scope), overlay,
            (element, scope) -> Skins.of(element, player, scope)));
    }

    Dialog create(final Session session, final RenderContext context, final Component canvas) {
        final Design design = session.dialog().design();
        final DialogBase base = DialogBase.builder(Component.empty())
            .externalTitle(Component.text(design.title().isBlank() ? design.id() : design.title()))
            .canCloseWithEscape(design.closeOnEscape())
            .pause(false)
            // 画面を閉じるかどうかはサーバーが決める。次のダイアログへ切り替えるときのちらつきも防げる。
            .afterAction(DialogBase.DialogAfterAction.NONE)
            .body(List.of(DialogBody.plainMessage(canvas, design.width())))
            .inputs(design.inputs().stream().map(i -> InputFactory.create(i, context)).toList())
            .build();
        final List<ActionButton> buttons = IntStream.range(0, design.buttons().size())
            .mapToObj(i -> button(design.buttons().get(i),
                new ClickPayload(session.token(), ClickPayload.buttonTarget(i)), context))
            .toList();
        // notice や multi_action は標準ボタンが必須なので、ボタンのない画面は空の一覧ダイアログで作る
        final DialogType type = buttons.isEmpty()
            ? DialogType.dialogList(RegistrySet.valueSet(RegistryKey.DIALOG, List.of())).build()
            : DialogType.multiAction(buttons, null, design.buttonColumns());
        return Dialog.create(factory -> factory.empty().base(base).type(type));
    }

    private static ClickEvent<?> click(
        final Design.Action action, final ClickPayload payload, final RenderContext context
    ) {
        if (action == null) {
            return null;
        }
        return switch (action.type()) {
            case NONE -> null;
            case URL -> {
                final String url = Template.url(action.value(), context);
                yield url == null ? null : ClickEvent.openUrl(url);
            }
            case COPY -> ClickEvent.copyToClipboard(Template.plain(action.value(), context));
            case COMMAND, CONSOLE, OPEN, CLOSE, EVENT, NEXT, PREVIOUS -> ClickEvent.custom(ClickPayload.ID, payload.toNbt());
        };
    }

    private static ActionButton button(
        final Design.Button button, final ClickPayload payload, final RenderContext context
    ) {
        final Design.Action action = button.action();
        final DialogAction dialogAction;
        if (action == null || action.type() == ActionType.NONE) {
            dialogAction = null;
        } else if (action.type().isClientSide()) {
            final ClickEvent<?> click = click(action, payload, context);
            dialogAction = click == null ? null : DialogAction.staticAction(click);
        } else {
            // 入力値を一緒に送れるのは customClick だけ
            dialogAction = DialogAction.customClick(ClickPayload.ID, payload.toNbt());
        }
        final Component tooltip = button.tooltip() == null || button.tooltip().isBlank()
            ? null
            : Template.render(button.tooltip(), context);
        return ActionButton.create(Template.render(button.label(), context), tooltip, button.width(), dialogAction);
    }
}
