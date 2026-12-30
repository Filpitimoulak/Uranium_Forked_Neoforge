#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// A ring around the player in the height of the clouds, from a little inside of where Minecraft's clouds end.
// TextureMat[0]: cell of the player, radius of Minecraft's clouds in cells, reach in blocks. ModelOffset.y: height above the eyes.
const int AROUND = 48;
const int RINGS = 6;

layout(location = 0) out vec3 fromCamera;

void main() {
    int corner = gl_VertexIndex % 6;
    int piece = gl_VertexIndex / 6;
    int out_ = corner == 1 || corner == 2 || corner == 4 ? 1 : 0;
    int next = corner == 2 || corner == 4 || corner == 5 ? 1 : 0;
    float from = max(TextureMat[0].z - 3.0, 0.5) * 12.0;
    float to = TextureMat[0].w * 1.003;
    float far = from * pow(to / from, float(piece / AROUND + out_) / float(RINGS));
    float angle = float((piece + next) % AROUND) * (6.28318530718 / float(AROUND));
    fromCamera = vec3(cos(angle) * far, ModelOffset.y, sin(angle) * far);
    gl_Position = ProjMat * ModelViewMat * vec4(fromCamera, 1.0);
}
