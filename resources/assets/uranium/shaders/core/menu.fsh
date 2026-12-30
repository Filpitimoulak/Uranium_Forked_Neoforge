#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

// Colors are already multiplied by their alpha. Light has an alpha of 0: it only adds, and must not be left out for that.
void main() {
    fragColor = texture(Sampler0, texCoord0) * vertexColor;
}
