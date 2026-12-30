package dev.uranium.client.menu.glow;

/**
 * A baked light: brightness over black, to be added to what is behind it.
 *
 * @param pad how far the light reaches beyond the shape it belongs to, on each side
 */
public record Glow(int width, int height, int pad, int[] argb) {
}
