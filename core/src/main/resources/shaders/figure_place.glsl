// プレイヤーの顔を出すための文字を横取りし、全身を描く枠に広げてキャンバス上の定位置に置く。
// 影の色には、目印と、figure_table.glsl の何番目かだけが入る。詰め方は FigureSprite.java に対応する。

// 0: 関係のない文字、1: 立体を描く枠、2: 消す文字
// figure は枠の中の位置と、描き方（1 + 細腕 1 + 回転 2）
int magicaldialog_figure_vertex(
    vec4 color, vec2 uv, vec2 vertex, mat4 projection, sampler2D skin, out vec2 position, out vec3 figure
) {
    position = vec2(0.0);
    figure = vec3(0.0);
    vec2 corner = uv * 8.0 - 1.0; // 顔は 64x64 の (8, 8) から 8x8
    if (textureSize(skin, 0) != ivec2(64) || any(greaterThan(abs(corner - round(corner)), vec2(0.001)))
        || any(notEqual(clamp(round(corner), 0.0, 1.0), round(corner)))) {
        return 0;
    }
    corner = round(corner);
    ivec4 bits = ivec4(round(color * 255.0));
    if (bits == ivec4(0x8A, 0x6D, 0x3C, 0xFF)) {
        return 2;
    }
    // 薄くなっていく途中の普通の顔文字は、どんな色と不透明度にもなり得る。偶然の一致を避けるため、目印は長くとる。
    int index = ((bits.g & 7) << 8) | bits.b;
    if (bits.a != 0x9D || bits.r != 0x6B || (bits.g >> 5) != 5 || index >= MAGICALDIALOG_FIGURE_COUNT) {
        return 0;
    }
    // 中心の横位置、上端、高さ、中身の高さ
    vec4 place = MAGICALDIALOG_FIGURES[index];
    vec2 size = place.z * vec2(MAGICALDIALOG_FIGURE_VIEW.x / MAGICALDIALOG_FIGURE_VIEW.y, 1.0);
    vec2 origin;
    if (place.w < 0.0) {
        // 常に出すものはキャンバスの行頭にあるので、そこから左上を求める。スクロールにも追従する。
        origin = vertex - corner * 8.0 - vec2(10.0, 4.0);
    } else {
        // ツールチップの中のものは、画面の大きさから求める。hover.glsl と同じ計算
        vec2 screen = ceil(2.0 / abs(vec2(projection[0][0], projection[1][1])) - 0.001);
        origin = vec2(floor(screen.x / 2.0), max(33.0, min(63.0, screen.y - 5.0 - place.w)));
    }
    position = origin + place.xy + (corner - vec2(0.5, 0.0)) * size;
    figure = vec3((corner - 0.5) * vec2(1.0, -1.0) * MAGICALDIALOG_FIGURE_VIEW, float(1 + ((bits.g >> 3) & 3)));
    return 1;
}
