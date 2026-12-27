// プレイヤーの顔を出すための文字を横取りし、同じスキン画像から全身を立体として描く。
// 頂点シェーダーが枠を定位置に置き、フラグメントシェーダーが画素ごとに視線と箱の交点を求める。
// 影の色への詰め方は FigureSprite.java に対応する。

const vec2 MAGICALDIALOG_FIGURE_VIEW = vec2(22.5, 36.0); // 枠に収める範囲。スキンの 1 画素が 1
const float MAGICALDIALOG_TURN_TICKS = 48.0;             // 24000 の約数にすると、時刻が 0 に戻っても飛ばない

// 影の色を継いだだけの普通の顔文字を、情報と取り違えないための判定。名前付きの色とその影だけでできた色を弾く。
bool magicaldialog_plain(ivec3 rgb) {
    ivec3 rest = rgb % 85;
    ivec3 shade = rgb % 21;
    return all(bvec3(rest.r * shade.r == 0, rest.g * shade.g == 0, rest.b * shade.b == 0));
}

// 0: 関係のない文字、1: 立体を描く枠、2: 消す文字
// figure は枠の中の位置と、描き方（1 + 細腕 1 + 回転 2）
int magicaldialog_figure_vertex(
    vec4 color, vec2 uv, mat4 projection, sampler2D skin, out vec2 position, out vec3 figure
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
    if (bits.a < 128 || bits.a == 255 || magicaldialog_plain(bits.rgb)) {
        return 0;
    }
    int x = (((bits.a & 1) << 7) | (bits.r >> 1)) * 4 - 512;
    int y = (((bits.r & 1) << 6) | (bits.g >> 2)) * 4;
    int content = ((bits.g & 3) << 8) | bits.b;
    float height = float(((bits.a >> 1) & 15) + 1) * 16.0;

    vec2 screen = ceil(2.0 / abs(vec2(projection[0][0], projection[1][1])) - 0.001);
    float top = max(33.0, min(63.0, screen.y - 5.0 - float(content)));
    float width = height * MAGICALDIALOG_FIGURE_VIEW.x / MAGICALDIALOG_FIGURE_VIEW.y;
    position = vec2(floor(screen.x / 2.0) + float(x) + (corner.x - 0.5) * width, top + float(y) + corner.y * height);
    figure = vec3((corner - 0.5) * vec2(1.0, -1.0) * MAGICALDIALOG_FIGURE_VIEW, float(1 + ((bits.a >> 5) & 3)));
    return 1;
}

// 箱の面の上の点 q（0 から 1）に当たる、スキン画像の色。展開図はどの部位も同じ並び。
vec4 magicaldialog_face(sampler2D skin, ivec2 origin, ivec3 size, vec3 normal, vec3 q) {
    int w = size.x, h = size.y, d = size.z;
    ivec2 place, extent;
    vec2 at;
    if (abs(normal.z) > 0.5) {
        place = normal.z > 0.0 ? ivec2(d, d) : ivec2(2 * d + w, d);
        extent = ivec2(w, h);
        at = vec2(normal.z > 0.0 ? q.x : 1.0 - q.x, 1.0 - q.y);
    } else if (abs(normal.x) > 0.5) {
        place = normal.x < 0.0 ? ivec2(0, d) : ivec2(d + w, d);
        extent = ivec2(d, h);
        at = vec2(normal.x < 0.0 ? q.z : 1.0 - q.z, 1.0 - q.y);
    } else {
        place = normal.y > 0.0 ? ivec2(d, 0) : ivec2(d + w, 0);
        extent = ivec2(w, d);
        at = q.xz;
    }
    return texelFetch(skin, origin + place + clamp(ivec2(floor(at * vec2(extent))), ivec2(0), extent - 1), 0);
}

void magicaldialog_box(
    sampler2D skin, vec3 from, vec3 ray, vec3 light, ivec2 origin, ivec3 size, vec3 center, float grow, bool outer,
    inout float nearest, inout vec4 color
) {
    vec3 extent = vec3(size) * 0.5 + grow;
    vec3 local = from - center;
    vec3 a = (-extent - local) / ray;
    vec3 b = (extent - local) / ray;
    vec3 near = min(a, b);
    vec3 far = max(a, b);
    float enter = max(near.x, max(near.y, near.z));
    float leave = min(far.x, min(far.y, far.z));
    if (enter > leave) {
        return;
    }
    // 上着の透けた所からは、反対側の面の裏が見える
    for (int side = 0; side < (outer ? 2 : 1); side++) {
        float t = side == 0 ? enter : leave;
        if (t >= nearest) {
            return;
        }
        vec3 normal = side == 0
            ? -sign(ray) * vec3(equal(near, vec3(enter)))
            : sign(ray) * vec3(equal(far, vec3(leave)));
        vec4 texel = magicaldialog_face(skin, origin, size, normal, (local + ray * t) / extent * 0.5 + 0.5);
        if (!outer || texel.a > 0.1) {
            nearest = t;
            color = vec4(texel.rgb * (0.62 + 0.38 * max(0.0, dot(normal, light))), 1.0);
            return;
        }
    }
}

vec4 magicaldialog_figure_ray(sampler2D skin, vec2 point, mat3 toModel, bool slim) {
    vec3 from = toModel * vec3(point, 100.0) + vec3(0.0, 16.0, 0.0);
    vec3 ray = toModel * vec3(0.0, 0.0, -1.0);
    ray += vec3(lessThan(abs(ray), vec3(1e-5))) * 1e-5; // 面に平行な視線での 0 除算を避ける
    vec3 light = toModel * vec3(-0.35, 0.55, 0.76);
    ivec3 arm = ivec3(slim ? 3 : 4, 12, 4);
    float shoulder = slim ? 5.5 : 6.0;
    float nearest = 1e6;
    vec4 color = vec4(0.0);
    for (int layer = 0; layer < 2; layer++) {
        bool outer = layer == 1;
        float grow = outer ? 0.25 : 0.0;
        magicaldialog_box(skin, from, ray, light, outer ? ivec2(32, 0) : ivec2(0, 0), ivec3(8), vec3(0.0, 28.0, 0.0), grow * 2.0, outer, nearest, color);
        magicaldialog_box(skin, from, ray, light, outer ? ivec2(16, 32) : ivec2(16, 16), ivec3(8, 12, 4), vec3(0.0, 18.0, 0.0), grow, outer, nearest, color);
        magicaldialog_box(skin, from, ray, light, outer ? ivec2(40, 32) : ivec2(40, 16), arm, vec3(-shoulder, 18.0, 0.0), grow, outer, nearest, color);
        magicaldialog_box(skin, from, ray, light, outer ? ivec2(48, 48) : ivec2(32, 48), arm, vec3(shoulder, 18.0, 0.0), grow, outer, nearest, color);
        magicaldialog_box(skin, from, ray, light, outer ? ivec2(0, 32) : ivec2(0, 16), ivec3(4, 12, 4), vec3(-2.0, 6.0, 0.0), grow, outer, nearest, color);
        magicaldialog_box(skin, from, ray, light, outer ? ivec2(0, 48) : ivec2(16, 48), ivec3(4, 12, 4), vec3(2.0, 6.0, 0.0), grow, outer, nearest, color);
    }
    return color;
}

// dx、dy は画面の 1 画素あたりの point の変化。1 画素を 4 回に分けて調べ、輪郭を滑らかにする。
vec4 magicaldialog_figure(sampler2D skin, vec3 figure, vec2 dx, vec2 dy, float gameTime) {
    int flags = int(round(figure.z)) - 1;
    float turn = (flags & 2) != 0 ? fract(gameTime * 24000.0 / MAGICALDIALOG_TURN_TICKS) : 0.0;
    float yaw = radians(turn * 360.0 - 25.0);
    float pitch = radians(14.0);
    // 列の順に行を書いているので、どちらも逆回転になる
    mat3 toModel = mat3(cos(yaw), 0.0, sin(yaw), 0.0, 1.0, 0.0, -sin(yaw), 0.0, cos(yaw))
        * mat3(1.0, 0.0, 0.0, 0.0, cos(pitch), -sin(pitch), 0.0, sin(pitch), cos(pitch));
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 4; i++) {
        vec2 offset = vec2(float(i & 1) - 0.5, float(i >> 1) - 0.5) * 0.5;
        sum += magicaldialog_figure_ray(skin, figure.xy + dx * offset.x + dy * offset.y, toModel, (flags & 1) != 0);
    }
    return sum.a > 0.0 ? vec4(sum.rgb / sum.a, sum.a * 0.25) : vec4(0.0);
}
