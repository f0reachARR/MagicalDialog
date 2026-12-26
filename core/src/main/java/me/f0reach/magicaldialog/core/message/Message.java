package me.f0reach.magicaldialog.core.message;

import java.util.List;
import java.util.Locale;

/** 表示するときに言語が決まる文。 */
public record Message(Text text, List<Object> args) {
    /** 引数に Message を渡すと、同じ言語で埋め込む。 */
    public String in(final Locale locale) {
        String out = text.template(locale);
        for (int i = 0; i < args.size(); i++) {
            final Object arg = args.get(i);
            out = out.replace("{" + i + "}", arg instanceof Message nested ? nested.in(locale) : String.valueOf(arg));
        }
        return out;
    }

    /** サーバーの言語。ログに使う。 */
    @Override
    public String toString() {
        return in(Locale.getDefault());
    }
}
