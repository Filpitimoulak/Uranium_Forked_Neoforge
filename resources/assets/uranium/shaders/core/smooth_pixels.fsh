#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

// The game's shader for text hands its values over in other places than the one for pictures.
#ifdef TEXT
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
#else
layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
#endif

layout(location = 0) out vec4 fragColor;

#ifdef TEXT
vec4 samplePremultiplied(vec2 uv) {
#ifdef IS_GRAYSCALE
    float a = textureLod(Sampler0, uv, 0.0).r;
    return vec4(a, a, a, a);
#else
    vec4 c = textureLod(Sampler0, uv, 0.0);
    return vec4(c.rgb * c.a, c.a);
#endif
}

// Mixes the texels that a pixel of the screen covers by how much of each it covers, weighted by alpha so transparent gutters never darken strokes.
vec4 coveredText(vec2 uv) {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 place = uv * size;
    vec2 width = max(fwidth(place), vec2(1.0e-6));
    if (max(width.x, width.y) >= 1.0) {
        vec4 c = samplePremultiplied(uv);
        return c.a > 0.0 ? vec4(c.rgb / c.a, c.a) : vec4(0.0);
    }

    vec2 border = floor(place + 0.5);
    vec2 beyond = clamp((place - border) / width + 0.5, 0.0, 1.0);
    vec2 low = (border - 0.5) / size;
    vec2 high = (border + 0.5) / size;
    vec4 pm = mix(
        mix(samplePremultiplied(low), samplePremultiplied(vec2(high.x, low.y)), beyond.x),
        mix(samplePremultiplied(vec2(low.x, high.y)), samplePremultiplied(high), beyond.x),
        beyond.y);
    return pm.a > 0.0 ? vec4(pm.rgb / pm.a, pm.a) : vec4(0.0);
}
#else
// Mixes the texels that a pixel of the screen covers by how much of each it covers. Colors are already premultiplied (alpha 0 is additive light).
vec4 covered(vec2 uv) {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 place = uv * size;
    vec2 width = max(fwidth(place), vec2(1.0e-6));
    if (max(width.x, width.y) >= 1.0) {
        return textureLod(Sampler0, uv, 0.0);
    }

    vec2 border = floor(place + 0.5);
    vec2 beyond = clamp((place - border) / width + 0.5, 0.0, 1.0);
    vec2 low = (border - 0.5) / size;
    vec2 high = (border + 0.5) / size;
    return mix(
        mix(textureLod(Sampler0, low, 0.0), textureLod(Sampler0, vec2(high.x, low.y), 0.0), beyond.x),
        mix(textureLod(Sampler0, vec2(low.x, high.y), 0.0), textureLod(Sampler0, high, 0.0), beyond.x),
        beyond.y);
}
#endif

void main() {
#ifdef TEXT
    vec4 color = coveredText(texCoord0) * vertexColor * ColorModulator;
    if (color.a < 0.004) {
        discard;
    }
#else
    vec4 color = covered(texCoord0) * vertexColor;
#endif
    fragColor = color;
}
