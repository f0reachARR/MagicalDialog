// ホバー表示のタイルを、ツールチップの位置からキャンバス上の定位置へ動かす。
// 色の詰め方は HoverTile.java、画面内の位置は DialogScreen と HeaderAndFooterLayout の計算に対応する。
bool magicaldialog_hover(vec4 color, vec2 uv, mat4 projection, out vec2 position) {
    position = vec2(0.0);
    ivec3 rgb = ivec3(round(color.rgb * 255.0));
    // アトラスいっぱいのグリフは、すべての頂点が UV の隅にある。ただし普通の文字も、アトラスの先頭に
    // 置かれたものは頂点の 1 つが隅に来るので、目印には名前付きの色とその影のどれとも重ならない値を使う。
    vec2 corner = round(uv);
    if ((rgb.r >> 4) != 9 || color.a < 0.99 || any(greaterThan(abs(uv - corner), vec2(0.0002)))) {
        return false;
    }
    int column = rgb.r & 15;
    int row = rgb.g >> 4;
    int scale = ((rgb.g >> 2) & 3) + 1;
    int content = ((rgb.g & 3) << 8) | rgb.b;

    // キャンバスは最大 1024x512 なので、それを外れる位置は偶然同じ目印を持つ普通の文字
    if (abs(column - 8) > 2 * scale || row >= 2 * scale) {
        return false;
    }

    float tile = float(256 / scale);
    vec2 screen = ceil(2.0 / abs(vec2(projection[0][0], projection[1][1])) - 0.001);
    float top = max(33.0, min(63.0, screen.y - 5.0 - float(content)));
    vec2 origin = vec2(floor(screen.x / 2.0) + float(column - 8) * tile, top + float(row) * tile);
    position = origin + corner * 256.0 / float(scale);
    return true;
}
