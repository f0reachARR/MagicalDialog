package dev.f0reach.magicaldialog.core.design;

import com.google.gson.annotations.SerializedName;

public enum ElementType {
    @SerializedName("box") BOX,
    @SerializedName("image") IMAGE,
    @SerializedName("live") LIVE,
    @SerializedName("hotspot") HOTSPOT;

    /** ブラウザで画像に焼き込まれる種類か。 */
    public boolean isBaked() {
        return this == BOX || this == IMAGE;
    }
}
