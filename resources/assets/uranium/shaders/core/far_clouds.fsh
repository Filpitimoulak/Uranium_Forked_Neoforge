#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

// The cells of Minecraft's clouds without their shapes. What is smaller than a pixel becomes the mean of its area.
uniform sampler2D CloudCells;

layout(location = 0) in vec3 fromCamera;

layout(location = 0) out vec4 fragColor;

// The mean of an exponentially thinning air between two heights: the integral of exp(-h), divided by the way.
// Haze lies near the ground: how much of it is between two heights, 1 if both are at the level of the sea. lies: that level, and 1 through the height at which 37 % is left.
float air_between(float one, float other, vec2 lies) {
    float low = max(min(one, other) - lies.x, 0.0) * lies.y;
    float high = max(max(one, other) - lies.x, 0.0) * lies.y;
    return high - low < 0.001 ? exp(-low) : (exp(-low) - exp(-high)) / (high - low);
}

float cover(vec2 place, vec2 dx, vec2 dy) {
    // Sharp borders between cells, one pixel wide.
    vec2 wide = clamp(abs(dx) + abs(dy), 0.0001, 1.0);
    vec2 corner = floor(place + 0.5);
    vec2 spot = corner + clamp((place - corner) / wide, -0.5, 0.5);
    vec2 size = vec2(textureSize(CloudCells, 0));
    return textureGrad(CloudCells, (spot + TextureMat[0].xy) / size, dx / size, dy / size).r;
}

void main() {
    vec2 place = (fromCamera.xz - ModelOffset.xz) / 12.0;
    vec2 dx = dFdx(place);
    vec2 dy = dFdy(place);
    vec2 cell = floor(place);
    // Minecraft has drawn this one.
    if (dot(cell, cell) <= TextureMat[0].z * TextureMat[0].z) {
        discard;
    }

    // The side toward the player, and what stands behind a gap in it: the sides of the clouds, up to four blocks high.
    float flat_ = cover(place, dx, dy);
    float side = 0.0;
    if (TextureMat[1].x != 0.0) {
        vec2 through = fromCamera.xz * (TextureMat[1].x / fromCamera.y) / 12.0;
        through *= min(1.0, 2.0 / max(length(through), 0.0001));
        side = (1.0 - flat_) * max(cover(place + 0.5 * through, dx, dy), cover(place + through, dx, dy));
    }

    float all = flat_ + side;
    float far = length(fromCamera);
    float alpha = all * ColorModulator.a * (1.0 - linear_fog_value(far, 0.0, FogCloudsEnd)) * (1.0 - smoothstep(0.7, 1.0, length(fromCamera.xz) / TextureMat[0].w));
    // TextureMat[2]: where the air begins, 1 through its length, how much it hides at most, height of the eyes. TextureMat[3]: see air_between.
    float beyond = max(length(fromCamera.xz) - TextureMat[2].x, 0.0);
    float air = TextureMat[2].z * (1.0 - exp(-beyond * TextureMat[2].y)) * air_between(TextureMat[2].w, TextureMat[2].w + fromCamera.y, TextureMat[3].xy);
    if (TextureMat[2].z > 0.0) {
        // As the land below, which goes over into the fog until its end.
        air += (1.0 - air) * clamp(beyond / max(TextureMat[0].w - TextureMat[2].x, 1.0), 0.0, 1.0);
        alpha *= 1.0 - air * air;
    }

    if (alpha < 0.004) {
        discard;
    }

    fragColor = vec4(mix(ColorModulator.rgb * (TextureMat[1].y * flat_ + TextureMat[1].z * side) / all, FogColor.rgb, air), alpha);
}
