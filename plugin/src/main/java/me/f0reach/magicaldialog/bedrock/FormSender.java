package me.f0reach.magicaldialog.bedrock;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import me.f0reach.magicaldialog.core.message.Text;
import org.geysermc.geyser.api.connection.GeyserConnection;

/**
 * 統合版のフォームを組み立てて送る。
 *
 * <p>フォームの型（Cumulus）は Geyser と Floodgate の両方の jar に入っている。直接参照すると Floodgate 側に
 * 解決され、Geyser に渡せないことがあるので、Geyser が受け取る型そのものからリフレクションでたどる。
 */
final class FormSender {
    private final Method send;
    private final Method create;
    private final Method title;
    private final Method content;
    private final Method button;
    private final Method imageButton;
    private final Object url;
    private final Method onResult;
    private final Method build;
    private final Method clickedButton;

    FormSender() {
        try {
            final Class<?> form = Class.forName("org.geysermc.cumulus.form.Form", true,
                GeyserConnection.class.getClassLoader());
            send = GeyserConnection.class.getMethod("sendForm", form);
            final ClassLoader loader = form.getClassLoader();
            final Class<?> builder = Class.forName("org.geysermc.cumulus.form.SimpleForm$Builder", true, loader);
            create = Class.forName("org.geysermc.cumulus.form.SimpleForm", true, loader).getMethod("builder");
            title = builder.getMethod("title", String.class);
            content = builder.getMethod("content", String.class);
            button = builder.getMethod("button", String.class);
            final Class<?> type = Class.forName("org.geysermc.cumulus.util.FormImage$Type", true, loader);
            url = type.getMethod("valueOf", String.class).invoke(null, "URL");
            imageButton = builder.getMethod("button", String.class, type, String.class);
            onResult = builder.getMethod("validResultHandler", Consumer.class);
            build = builder.getMethod("build");
            clickedButton = Class.forName("org.geysermc.cumulus.response.SimpleFormResponse", true, loader)
                .getMethod("clickedButtonId");
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(Text.GEYSER_FORMS_UNSUPPORTED.of().toString(), e);
        }
    }

    /**
     * @param images  buttons の後ろに並べる画像の URL。空なら画像を付けない
     * @param clicked 押されたボタンの番号。Geyser のスレッドで呼ばれる
     */
    void send(
        final GeyserConnection connection, final String heading, final List<String> buttons, final List<String> images,
        final IntConsumer clicked
    ) {
        final Object builder = call(create, null);
        call(title, builder, heading);
        call(content, builder, "");
        buttons.forEach(text -> call(button, builder, text));
        for (final String image : images) {
            if (image.isEmpty()) {
                call(button, builder, "");
            } else {
                call(imageButton, builder, "", url, image);
            }
        }
        final Consumer<Object> handler = response -> clicked.accept((int) call(clickedButton, response));
        call(onResult, builder, handler);
        call(send, connection, call(build, builder));
    }

    private static Object call(final Method method, final Object target, final Object... args) {
        try {
            return method.invoke(target, args);
        } catch (final InvocationTargetException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : new IllegalStateException(e.getCause());
        } catch (final IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
