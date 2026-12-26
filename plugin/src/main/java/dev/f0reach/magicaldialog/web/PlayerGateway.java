package dev.f0reach.magicaldialog.web;

/** HTTP スレッドから Bukkit の API に直接触れないための窓口。 */
public interface PlayerGateway {
    Iterable<String> names();

    /** @return プレイヤーかダイアログが見つからなければ false */
    boolean show(String player, String dialog);
}
