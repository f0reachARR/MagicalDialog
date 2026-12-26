package dev.f0reach.magicaldialog.core.bedrock;

import java.util.Map;

/** @param forms 専用の見た目を持つダイアログ。入力欄や標準ボタンを使うものは含まない */
public record BedrockPack(byte[] zip, String hash, Map<String, BedrockForm> forms) {
}
