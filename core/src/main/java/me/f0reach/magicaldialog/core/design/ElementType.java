package me.f0reach.magicaldialog.core.design;

import com.google.gson.annotations.SerializedName;

public enum ElementType {
    @SerializedName("box") BOX,
    @SerializedName("image") IMAGE,
    @SerializedName("live") LIVE,
    /** スキンの全身を立体で描く。Java 版だけで動く。 */
    @SerializedName("figure") FIGURE,
    @SerializedName("hotspot") HOTSPOT;

    /** ブラウザで画像に焼き込まれる種類か。 */
    public boolean isBaked() {
        return this == BOX || this == IMAGE;
    }
}
