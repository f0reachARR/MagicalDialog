// コマを敷き詰めた 1 枚のうち、今の時刻のコマだけをキャンバス上の定位置に描く。
// 位置やコマ数は文字色に収まらないので、画像の最下行に埋めてある。並びは AnimationTile.java に対応する。
ivec3 magicaldialog_metadata(sampler2D atlas, int index) {
    vec4 texel = texelFetch(atlas, ivec2(index, 255), 0);
    // 不透明度 1/255 は、描かれない画素に情報を入れた印
    return int(round(texel.a * 255.0)) == 1 ? ivec3(round(texel.rgb * 255.0)) : ivec3(-1);
}

bool magicaldialog_animation(
    vec4 color, inout vec2 uv, mat4 projection, sampler2D atlas, float gameTime, out vec2 position
) {
    position = vec2(0.0);
    ivec3 rgb = ivec3(round(color.rgb * 255.0));
    vec2 corner = round(uv);
    if (rgb.r != 0x8A || (rgb.g >> 4) != 5 || color.a < 0.99 || any(greaterThan(abs(uv - corner), vec2(0.0002)))) {
        return false;
    }
    ivec3 place = magicaldialog_metadata(atlas, 0);
    ivec3 size = magicaldialog_metadata(atlas, 1);
    ivec3 frames = magicaldialog_metadata(atlas, 2);
    if (place.r < 0 || size.r < 0 || frames.r < 0 || frames.b == 0) {
        return false;
    }
    int scale = ((rgb.g >> 2) & 3) + 1;
    int content = ((rgb.g & 3) << 8) | rgb.b;
    int location = (place.r << 16) | (place.g << 8) | place.b;
    vec2 cell = vec2(size.rg + 1);

    // GameTime は 24000 ティックで 0 から 1 まで進む
    int tick = int(floor(gameTime * 24000.0));
    int index = (tick / (size.b + 1)) % frames.b - frames.r;
    if (index < 0 || index >= frames.g) {
        // 今のコマは別の画像にある。大きさ 0 にして消す。
        return true;
    }

    vec2 screen = ceil(2.0 / abs(vec2(projection[0][0], projection[1][1])) - 0.001);
    float top = max(33.0, min(63.0, screen.y - 5.0 - float(content)));
    position = vec2(floor(screen.x / 2.0) + float((location >> 9) - 512), top + float(location & 511)) + corner * cell;

    ivec2 pixels = (size.rg + 1) * scale;
    int columns = 256 / pixels.x;
    uv = (vec2(index % columns, index / columns) + corner) * vec2(pixels) / 256.0;
    return true;
}
