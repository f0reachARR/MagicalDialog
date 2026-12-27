package me.f0reach.magicaldialog.integration;

import me.f0reach.magicaldialog.api.DialogBehavior;
import org.bukkit.plugin.Plugin;

/** 画面の値と処理と、それを渡したプラグイン。 */
public record Bound(Plugin owner, DialogBehavior behavior) {
}
