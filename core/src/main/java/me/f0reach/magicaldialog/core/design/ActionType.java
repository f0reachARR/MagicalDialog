package me.f0reach.magicaldialog.core.design;

import com.google.gson.annotations.SerializedName;

public enum ActionType {
    @SerializedName("none") NONE(false),
    @SerializedName("command") COMMAND(true),
    @SerializedName("console") CONSOLE(true),
    @SerializedName("open") OPEN(true),
    @SerializedName("close") CLOSE(false),
    @SerializedName("url") URL(true),
    @SerializedName("copy") COPY(true),
    @SerializedName("event") EVENT(true),
    /** 一覧のページをめくる。値は一覧の名前 */
    @SerializedName("next") NEXT(true),
    @SerializedName("previous") PREVIOUS(true);

    private final boolean needsValue;

    ActionType(final boolean needsValue) {
        this.needsValue = needsValue;
    }

    public boolean needsValue() {
        return needsValue;
    }

    /** サーバーを介さず、クライアントだけで完結する動作か。 */
    public boolean isClientSide() {
        return this == URL || this == COPY;
    }
}
