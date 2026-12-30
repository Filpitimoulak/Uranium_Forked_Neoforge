#version 330
#extension GL_ARB_separate_shader_objects : require

// A green radioactive front sweeps from the horizon to the player along the real depth of the world, and leaves it almost black.
// On the way back it runs from the player outwards. One full-screen pass over a copy of the world without hand and HUD.

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

layout(std140) uniform Wave {
    vec3 CamRight;      // unit vectors of the camera
    float MaxDist;      // about the distance that can be seen, in blocks
    vec3 CamUp;
    float CellSize;     // pixels of the screen, one cell is 4 by 4 GUI pixels
    vec3 CamForward;
    float WaveTime;     // seconds since the front started
    vec2 TanHalfFov;
    vec2 ScreenSize;
    vec2 DepthRow;      // the two numbers of the projection that turn a distance into a depth
    float Pausing;      // 1 = the world goes dark, 0 = it comes back
    float Sweeping;     // 0 = the wave is over
    float HasDepth;     // 0 = the front comes from the middle of the screen instead
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const vec3 GREEN = vec3(.385, 1., .24);
const float DARK = .025;    // what is left of the world behind a menu

// Another number for each cell, from 0 up to 1. Whole numbers, so every graphics card gets the same ones.
float hash(vec2 p) {
    uint n = uint(p.x) * 0xD3A84B6Du + uint(p.y) * 0x6F29E3B5u;
    n = (n ^ n >> 16) * 0xA91C5D47u;
    n = (n ^ n >> 13) * 0x6F29E3B5u;
    return float((n ^ n >> 16) >> 8) / 16777216.;
}

// The middle of a pixel. Without this many places lie exactly between two of them, and every graphics card chooses another one.
vec2 middle(vec2 cells) {
    return (floor(cells * CellSize) + .5) / ScreenSize;
}

// 1 = at the camera, 0 = as far as one can see. In the sky it depends on how high one looks.
float nearness(vec2 cells) {
    vec2 p = cells * CellSize / ScreenSize * 2. - 1.;
    if (HasDepth == 0.) {
        return clamp(length(p) / 1.415, 0., 1.);
    }

    vec3 d = CamForward + CamRight * p.x * TanHalfFov.x + CamUp * p.y * TanHalfFov.y;
    float z = textureLod(SceneDepth, middle(cells), 0.).r;
    if (z <= 0.) {
        return .8 * clamp(abs(normalize(d).y) * 1.25, 0., 1.);
    }

    #ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    z = z * 2. - 1.;
    #endif
    float v = DepthRow.y / (z + DepthRow.x);
    return 1. - clamp(log(max(v * length(d), 1.3) / 1.3) / log(MaxDist), 0., .97);
}

void main() {
    vec2 id = floor(texCoord * ScreenSize / CellSize);
    vec3 raw = textureLod(SceneColor, texCoord, 0.).rgb;
    vec3 c = vec3(0.);
    for (int i = 0; i < 4; i++) {
        c += textureLod(SceneColor, middle(id + vec2(i & 1, i >> 1) * .5 + .25), 0.).rgb * .25;
    }

    if (Sweeping == 0.) {
        fragColor = vec4(Pausing > 0. ? c * DARK : raw, 1.);
        return;
    }

    float n = nearness(id + .5);
    if (Pausing > 0.) {
        float s = WaveTime - .26 * (sqrt(.36 + 1.6 * n) - .6) / .8;     // seconds since the front passed
        if (s < 0.) {
            fragColor = vec4(mix(raw, GREEN, .59 * exp(s * 45.)), 1.);  // glow just ahead of it
            return;
        }

        float r = hash(id);
        float l = dot(c, vec3(.3, .59, .11));
        float g = exp(-s * (r > .996 ? 6. : 10.)) * (.3 + l * .95) * (.8 + r * .35);    // afterglow, a few embers linger
        float w = exp(-s * 60.) * .7;                                                   // hot edge
        float m = DARK + .55 * exp(-s * 34.);                                           // the world fades
        fragColor = vec4(c * m + vec3(g * .26 + w * .3, g + w, g * .1 + w * .08), 1.);
    } else {
        float s = WaveTime - .15 * (1. - n);
        fragColor = s < 0. ? vec4(c * DARK, 1.) : vec4(mix(raw, GREEN, .66 * exp(-s * 32.)), 1.);
    }
}
