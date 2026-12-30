#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <uranium:land_info.glsl>

// The lamps of far buildings, two texels each: x and z, then y and what it is. See dev.uranium.client.distant.NightLights.
uniform isamplerBuffer Lamps;
uniform usamplerBuffer LandReal;
uniform sampler2D Sampler2;

layout(location = 0) out vec2 place;
layout(location = 1) flat out vec3 lampColor;

const vec3 COLORS[4] = vec3[](vec3(1.0, 0.68, 0.32), vec3(1.0, 0.4, 0.14), vec3(0.3, 0.8, 0.95), vec3(0.85, 0.95, 1.0));
const int CUBE = 1;
const int WINDOW = 2;
const int LAVA = 3;

// As in distant_land.fsh: what the game draws itself has its own lamps.
bool isReal(ivec3 section) {
    if (any(greaterThan(abs(section.xz), ivec2(LandCamera.z)))) {
        return false;
    }

    ivec2 at = (section.xz + LandCamera.xy) & 127;
    int chunk = at.y * 128 + at.x;
    uint real = texelFetch(LandReal, chunk).r;
    if (real == 0u || real == 0xFFFFFFFFu) {
        return real != 0u;
    }

    int bit = section.y - int(texelFetch(LandReal, 16384 + chunk).r & 0xFFFFu);
    return bit > 31 || bit >= 0 && ((real >> uint(bit)) & 1u) != 0u;
}

void main() {
    int number = gl_VertexIndex >> 2;
    int corner = gl_VertexIndex & 3;
    place = vec2(corner >= 2 ? 1.0 : -1.0, corner == 1 || corner == 2 ? 1.0 : -1.0);
    ivec2 at = texelFetch(Lamps, 2 * number).xy;
    ivec2 what = texelFetch(Lamps, 2 * number + 1).xy;
    ivec3 world = ivec3(at.x, what.x, at.y);
    vec3 pos = vec3(world - CameraBlockPos) + CameraOffset + 0.5;
    int shape = what.y >> 8 & 15;
    int level = what.y >> 12 & 15;
    float distance = length(pos);

    // How bright the sky makes the land now: nothing by day, all of it at night.
    vec3 sky = sample_lightmap(Sampler2, ivec2(0, 240)).rgb;
    float strength = float(what.y & 15) / 15.0 * (1.0 - smoothstep(0.3, 0.7, max(sky.r, max(sky.g, sky.b))));
    // Real lamps have no such light around them. It begins with nothing where they end.
    strength *= smoothstep(LandFog.x, 1.5 * LandFog.x + 32.0, length(pos.xz));
    float near = linear_fog_value(distance, FogEnvironmentalStart, FogEnvironmentalEnd);
    float far = mix(LandFog.z, 1.0, clamp((length(pos.xz) - LandFog.x) / max(LandFog.y - LandFog.x, 1.0), 0.0, 1.0));
    float fog = FogEnvironmentalEnd < 1.0e8 ? distance < LandFog.x ? near : far : 0.0;
    fog += (1.0 - fog) * float(LandWaves.w) * 0.001 * (1.0 - exp(-max(length(pos.xz) - LandFog.x, 0.0) / float(max(LandWaves.z, 1))));
    strength *= 1.0 - fog;

    // In pixels, from the middle to the edge. A smaller one would flicker when the camera moves, so it gets dimmer instead.
    float pixel = distance * LandWater.w * 10.0;
    float size = (shape == WINDOW ? 0.9 : 1.1) / pixel;
    // Lava shines by itself as soon as one can see it. Its surface would cut through the light of every block of it, and that would be stripes.
    strength *= shape == LAVA ? 1.0 - smoothstep(0.5, 1.6, size) : 1.0;
    strength *= (shape == WINDOW ? 0.55 : 0.9) * pow(min(size / 1.6, 1.0), 0.6);
    size = max(size, 1.6);
    lampColor = COLORS[what.y >> 4 & 3] * strength;

    ivec3 section = ivec3(floor(vec3(world.xz - CameraBlockPos.xz + (CameraBlockPos.xz & 15), float(world.y - LandCamera.w * 16)).xzy / 16.0));
    // Out of its own block, so that it isn't hidden by it, but not through the wall behind which it stands. Wide columns are less exact.
    float out_of = shape == CUBE || shape == WINDOW ? 0.95 : 0.45;
    pos *= 1.0 - min((out_of + float((1 << level) - 1)) / distance, 0.5);
    gl_Position = LandMatrix * vec4(pos, 1.0);
    vec2 aside = place * size * 2.0 / ScreenSize;
    // The light is a disc that faces the camera. A wall that one looks at almost straight on would cut through it along a slanted line, so there it stands
    // as upright as the wall. From 8 degrees on it turns back, and from 15 on it is the plain disc again.
    vec3 facing = abs(pos) / max(length(pos), 0.001);
    float straight = max(facing.x, max(facing.y, facing.z));
    if (straight > 0.9659) {
        vec3 one = facing.x == straight ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
        vec3 other = facing.z == straight ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
        vec4 there = LandMatrix * vec4(pos + one, 1.0);
        vec4 here = LandMatrix * vec4(pos + other, 1.0);
        // On a flat wall the depth changes evenly over the screen.
        vec3 middle = gl_Position.xyz / gl_Position.w;
        vec3 u = there.xyz / there.w - middle;
        vec3 v = here.xyz / here.w - middle;
        float area = u.x * v.y - u.y * v.x;
        vec2 steps = abs(area) < 1.0e-12 ? vec2(0.0) : vec2(aside.x * v.y - aside.y * v.x, u.x * aside.y - u.y * aside.x) / area;
        gl_Position.z += (steps.x * u.z + steps.y * v.z) * gl_Position.w * smoothstep(0.9659, 0.9903, straight);
    }

    gl_Position.xy += aside * gl_Position.w;
    if (strength < 0.004 || isReal(section)) {
        gl_Position = vec4(0.0, 0.0, 0.0, 1.0);
    }
}
