#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const int TAPS = 4;
const float SHAPE = 16.0 / 9.0;

// The middle of the picture in 16:9. Every new pixel is the average of all the old ones that fall into it: each tap lies between
// four of them and gets their average for free.
void main() {
    vec2 size = vec2(textureSize(InSampler, 0));
    vec2 part = min(vec2(1.0), vec2(size.y * SHAPE / size.x, size.x / SHAPE / size.y));
    vec2 start = 0.5 + (texCoord - 0.5) * part;
    vec2 pixel = vec2(dFdx(texCoord.x), dFdy(texCoord.y)) * part;
    vec3 sum = vec3(0.0);
    for (int y = 0; y < TAPS; y++) {
        for (int x = 0; x < TAPS; x++) {
            sum += texture(InSampler, start + pixel * ((vec2(x, y) + 0.5) / float(TAPS) - 0.5)).rgb;
        }
    }

    fragColor = vec4(sum / float(TAPS * TAPS), 1.0);
}
