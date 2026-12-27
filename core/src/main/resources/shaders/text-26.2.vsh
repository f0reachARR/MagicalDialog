#version 330

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:sample_lightmap.glsl>
#endif

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <magicaldialog:hover.glsl>
#moj_import <magicaldialog:animation.glsl>
#moj_import <magicaldialog:figure.glsl>
#moj_import <magicaldialog:figure_table.glsl>
#moj_import <magicaldialog:figure_place.glsl>

uniform sampler2D Sampler0;

in vec3 Position;
in vec4 Color;
in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler2;
out float sphericalVertexDistance;
out float cylindricalVertexDistance;
#endif

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 magicaldialogFigure;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color * sample_lightmap(Sampler2, UV2);
#else
    vertexColor = Color;
#endif
    texCoord0 = UV0;

    vec2 hoverPosition;
    if (magicaldialog_hover(Color, UV0, ProjMat, hoverPosition)
        || magicaldialog_animation(Color, texCoord0, ProjMat, Sampler0, GameTime, hoverPosition)) {
        gl_Position = ProjMat * ModelViewMat * vec4(hoverPosition, Position.z, 1.0);
        vertexColor = vec4(1.0);
    }

    magicaldialogFigure = vec3(0.0);
#ifdef IS_GUI
    int figure = magicaldialog_figure_vertex(Color, UV0, Position.xy, ProjMat, Sampler0, hoverPosition, magicaldialogFigure);
    if (figure != 0) {
        gl_Position = figure == 1 ? ProjMat * ModelViewMat * vec4(hoverPosition, Position.z, 1.0) : vec4(0.0);
        vertexColor = vec4(1.0);
    }
#endif
}
