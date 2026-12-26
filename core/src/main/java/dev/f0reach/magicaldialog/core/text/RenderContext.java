package dev.f0reach.magicaldialog.core.text;

import java.util.function.UnaryOperator;

/**
 * 表示先のプレイヤーに依存する値。
 * {@link #apply} は {@code {name}} や {@code %papi%} の形のトークンを受け取り、未知のものには null を返す。
 */
public interface RenderContext extends UnaryOperator<String> {
    boolean hasPermission(String permission);
}
