#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec2 place;
layout(location = 1) flat in vec3 lampColor;

layout(location = 0) out vec4 fragColor;

void main() {
    // Bright in the middle, nothing at the edge.
    float inside = max(1.0 - dot(place, place), 0.0);
    fragColor = vec4(lampColor * inside * inside, 0.0);
}
