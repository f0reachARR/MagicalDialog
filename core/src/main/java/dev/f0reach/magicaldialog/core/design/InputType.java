package dev.f0reach.magicaldialog.core.design;

import com.google.gson.annotations.SerializedName;

public enum InputType {
    @SerializedName("text") TEXT,
    @SerializedName("boolean") BOOLEAN,
    @SerializedName("number") NUMBER,
    @SerializedName("option") OPTION
}
