#ifndef URANIUM_LAND_INFO_GLSL
#define URANIUM_LAND_INFO_GLSL

layout(std140) uniform LandInfo {
    mat4 LandMatrix;
    // The distance of the last real chunk, the end of the land, and how thick the fog is at the first of them. The last number is 1 if every size of columns gets a color of its own.
    vec4 LandFog;
    // The chunk you are in, how many chunks around it the game draws itself, and the lowest section of the world.
    ivec4 LandCamera;
    // How much of what is below water cannot be seen through it, how far away you can still look through it, and how light it is without any light.
    vec4 LandWater;
    // How the player lets the game filter textures (0 plain, 1 RGSS, 2 anisotropic), and the number of the smallest picture that the blocks have of theirs.
    // Then the haze: after how many blocks it has 63 % of its full strength, and that strength in thousandths.
    ivec4 LandWaves;
    // Soft Changes: the clock of the pieces, which starts again after 31 steps, and how many steps a change takes. How long real chunks take to replace the land,
    // 0 if none does so now, and their clock, both in hundredths of a second. It starts again after 1000.
    vec4 LandChange;
    // Distant Shading: how strong it is, and 1 if blocks have no dark corners. All 0 without it.
    // Then how many blocks away columns of one block end, and how high the camera is, as dev.uranium.distant.LandView counts both.
    vec4 LandShape;
    // The haze lies on the sea: its level, 1 through the height at which 37 % of it is left, and the height of the camera.
    vec4 LandAir;
};

// The mean of an exponentially thinning air between two heights: the integral of exp(-h), divided by the way.
// Haze lies near the ground: how much of it is between two heights, 1 if both are at the level of the sea. lies: that level, and 1 through the height at which 37 % is left.
float air_between(float one, float other, vec2 lies) {
    float low = max(min(one, other) - lies.x, 0.0) * lies.y;
    float high = max(max(one, other) - lies.x, 0.0) * lies.y;
    return high - low < 0.001 ? exp(-low) : (exp(-low) - exp(-high)) / (high - low);
}

// How bright the ground below water is. The number of the surface says how deep it is, up to 15, and how bright the ground would be in the sun: see LandMesher.bed.
float land_bed(int surface) {
    float level = float(15 - (surface & 15)) / 15.0;
    float lit = min(1.0, LandWater.z + level / (4.0 - 3.0 * level));
    return float(surface >> 4 & 15) / 15.5 * (lit + 1.0 - pow(1.0 - lit, 4.0)) / 2.0;
}

#endif
