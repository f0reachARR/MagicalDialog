package dev.f0reach.magicaldialog.core.design;

import com.google.gson.annotations.SerializedName;

public enum ConditionType {
    @SerializedName("permission") PERMISSION,
    @SerializedName("equals") EQUALS,
    @SerializedName("notEquals") NOT_EQUALS
}
