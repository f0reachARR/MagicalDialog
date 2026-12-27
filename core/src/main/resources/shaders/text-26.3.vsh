#version 330
#extension GL_ARB_separate_shader_objects : require

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>
#include <magicaldialog:hover.glsl>
#include <magicaldialog:animation.glsl>
#include <magicaldialog:figure.glsl>
#include <magicaldialog:figure_table.glsl>
#include <magicaldialog:figure_place.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
#endif

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out vec3 magicaldialogFigure;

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
