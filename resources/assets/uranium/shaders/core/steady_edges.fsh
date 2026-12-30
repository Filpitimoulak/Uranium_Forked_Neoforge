#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

// Smooth edges over time (TAA, after the published methods: Karis 2014, Salvi 2016). Each frame looks through another part of the pixel, and the
// picture so far is moved to where the camera looks now. What no longer fits the pixels around it is cut off, so that nothing leaves a trail.
// Far land has points smaller than a pixel. What is around a pixel is then another thing in each frame, and the limits would throw the past away again and
// again. Where only far land was for some frames and moves slowly, the limits are wider and the new frame counts less. How much so is in the alpha of the picture.
// ModelViewMat: from this screen to the last one. TextureMat[0]: 1 if there is a picture so far, 1 if depth goes from 0 to 1, how much it rains.
// TextureMat[1]: the depth where far land begins, and where it is far enough for all of this, then the part of the new frame there and how wide the limits are.
uniform sampler2D SteadyNow;
uniform sampler2D SteadyDepth;
uniform sampler2D SteadyBefore;

layout(location = 0) out vec4 fragColor;

vec3 split(vec3 c) {
    return vec3(0.25 * (c.r + c.b) + 0.5 * c.g, 0.5 * (c.r - c.b), 0.5 * c.g - 0.25 * (c.r + c.b));
}

vec3 join(vec3 c) {
    return vec3(c.x + c.y - c.z, c.x + c.z, c.x - c.y - c.z);
}

// Catmull-Rom, or the picture would get softer with every move. The weights and the places between texels are those of Matt Pettineo's SampleTextureCatmullRom,
// https://gist.github.com/TheRealMJP/c83b8c0f46b63f3a88a5986f4fa982b1, Copyright (c) 2019 MJP, MIT License: META-INF/uranium/LICENSE-MIT-CatmullRom.txt.
// Here without its four corners.
vec3 before(vec2 spot, vec2 size) {
    vec2 place = spot * size;
    vec2 middle = floor(place - 0.5) + 0.5;
    vec2 f = place - middle;
    vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
    vec2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
    vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
    vec2 w3 = f * f * (-0.5 + 0.5 * f);
    vec2 w12 = w1 + w2;
    vec2 p0 = (middle - 1.0) / size;
    vec2 p3 = (middle + 2.0) / size;
    vec2 p12 = (middle + w2 / w12) / size;
    vec4 sum = vec4(textureLod(SteadyBefore, p12, 0.0).rgb, 1.0) * w12.x * w12.y;
    sum += vec4(textureLod(SteadyBefore, vec2(p12.x, p0.y), 0.0).rgb, 1.0) * w12.x * w0.y;
    sum += vec4(textureLod(SteadyBefore, vec2(p0.x, p12.y), 0.0).rgb, 1.0) * w0.x * w12.y;
    sum += vec4(textureLod(SteadyBefore, vec2(p3.x, p12.y), 0.0).rgb, 1.0) * w3.x * w12.y;
    sum += vec4(textureLod(SteadyBefore, vec2(p12.x, p3.y), 0.0).rgb, 1.0) * w12.x * w3.y;
    return max(sum.rgb / sum.w, 0.0);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 last = textureSize(SteadyNow, 0) - 1;
    vec2 size = vec2(last + 1);
    vec3 here = texelFetch(SteadyNow, pixel, 0).rgb;
    if (TextureMat[0].x == 0.0) {
        fragColor = vec4(here, 0.0);
        return;
    }

    vec3 mean = vec3(0.0);
    vec3 square = vec3(0.0);
    vec3 least = vec3(9.0);
    vec3 most = vec3(-9.0);
    float nearest = 0.0;
    for (int i = 0; i < 9; i++) {
        ivec2 at = clamp(pixel + ivec2(i % 3 - 1, i / 3 - 1), ivec2(0), last);
        vec3 color = split(texelFetch(SteadyNow, at, 0).rgb);
        mean += color;
        square += color * color;
        least = min(least, color);
        most = max(most, color);
        // An edge moves with what is in front.
        nearest = max(nearest, texelFetch(SteadyDepth, at, 0).r);
    }

    // Not quite 0: the sky is far away, but it has a place.
    float depth = max(nearest, 1.0e-7);
    vec4 was = ModelViewMat * vec4(gl_FragCoord.xy / size * 2.0 - 1.0, TextureMat[0].y > 0.0 ? depth : depth * 2.0 - 1.0, 1.0);
    vec2 spot = was.xy / was.w * 0.5 + 0.5;
    if (was.w <= 0.0 || any(lessThan(spot, vec2(0.0))) || any(greaterThan(spot, vec2(1.0)))) {
        fragColor = vec4(here, 0.0);
        return;
    }

    // Rain and snow have no depth, so nobody knows whether they are in front. Neither does the sky have points.
    vec4 far = TextureMat[1];
    float slow = 1.0 - smoothstep(2.0, 12.0, length(spot * size - gl_FragCoord.xy));
    float calm = nearest > 0.0 ? clamp((far.x - nearest) / (far.x - far.y), 0.0, 1.0) * slow * (1.0 - TextureMat[0].z) : 0.0;
    float so = min(calm, textureLod(SteadyBefore, spot, 0.0).a);
    mean /= 9.0;
    vec3 spread = sqrt(max(square / 9.0 - mean * mean, 0.0));
    vec3 low = mix(max(least, mean - 1.25 * spread), mean - far.w * spread, so);
    vec3 high = mix(min(most, mean + 1.25 * spread), mean + far.w * spread, so);
    vec3 old = split(before(spot, size));
    // Toward the middle, as clip_aabb in https://github.com/playdeadgames/temporal, Copyright (c) 2015 Playdead, MIT License:
    // META-INF/uranium/LICENSE-MIT-Playdead.txt.
    vec3 center = 0.5 * (low + high);
    vec3 away = abs(old - center) / max(0.5 * (high - low), 0.0005);
    float out_ = max(away.x, max(away.y, away.z));
    old = out_ > 1.0 ? center + (old - center) / out_ : old;
    vec3 now = split(here);
    // A single bright spot counts less, or it would blink.
    // Rain and snow are thin and in another place in each frame, so the mean would be without them. What changes much counts more while they fall.
    vec3 change = abs(now - old);
    float part = mix(mix(0.1, far.z, so), 0.65, TextureMat[0].z * smoothstep(0.012, 0.06, max(change.x, max(change.y, change.z))));
    float nowCounts = part / (1.0 + now.x);
    float oldCounts = (1.0 - part) / (1.0 + old.x);
    fragColor = vec4(max(join((now * nowCounts + old * oldCounts) / (nowCounts + oldCounts)), 0.0), min(calm, so + 0.0833));
}
