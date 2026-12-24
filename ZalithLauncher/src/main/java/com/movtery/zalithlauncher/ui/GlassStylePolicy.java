package com.movtery.zalithlauncher.ui;

/** Glass strength is separate from opaque fill: even at 100% the wallpaper remains visible. */
public final class GlassStylePolicy {
    private GlassStylePolicy() {}
    private static int clamp(int alpha) { return Math.max(0, Math.min(255, alpha)); }
    public static int blurAlpha(int strength) { return Math.round(clamp(strength) * .72f); }
    public static int tintAlpha(int strength) { return Math.round(clamp(strength) * .42f); }
    public static int strokeAlpha(int strength) { return Math.round(clamp(strength) * .32f); }
    public static int contentPanelAlpha(int strength) { return Math.round(clamp(strength) * .78f); }

    /** Separable clamped-edge blur. Only used on the small cached wallpaper sample. */
    public static int[] blur(int[] input, int width, int height, int radius) {
        if (width < 1 || height < 1 || input.length != width * height) throw new IllegalArgumentException("bitmap size");
        int[] horizontal = new int[input.length], result = new int[input.length];
        radius = Math.max(0, Math.min(8, radius));
        int count = radius * 2 + 1;
        for (int y = 0; y < height; y++) {
            int r = 0, g = 0, b = 0, row = y * width;
            for (int k = -radius; k <= radius; k++) {
                int p = input[row + Math.max(0, Math.min(width - 1, k))];
                r += (p >>> 16) & 255; g += (p >>> 8) & 255; b += p & 255;
            }
            for (int x = 0; x < width; x++) {
                horizontal[row + x] = rgb(r / count, g / count, b / count);
                int leaving = input[row + Math.max(0, x - radius)];
                int entering = input[row + Math.min(width - 1, x + radius + 1)];
                r += ((entering >>> 16) & 255) - ((leaving >>> 16) & 255);
                g += ((entering >>> 8) & 255) - ((leaving >>> 8) & 255);
                b += (entering & 255) - (leaving & 255);
            }
        }
        for (int x = 0; x < width; x++) {
            int r = 0, g = 0, b = 0;
            for (int k = -radius; k <= radius; k++) {
                int p = horizontal[Math.max(0, Math.min(height - 1, k)) * width + x];
                r += (p >>> 16) & 255; g += (p >>> 8) & 255; b += p & 255;
            }
            for (int y = 0; y < height; y++) {
                result[y * width + x] = rgb(r / count, g / count, b / count);
                int leaving = horizontal[Math.max(0, y - radius) * width + x];
                int entering = horizontal[Math.min(height - 1, y + radius + 1) * width + x];
                r += ((entering >>> 16) & 255) - ((leaving >>> 16) & 255);
                g += ((entering >>> 8) & 255) - ((leaving >>> 8) & 255);
                b += (entering & 255) - (leaving & 255);
            }
        }
        return result;
    }
    private static int rgb(int r, int g, int b) { return 0xff000000 | (r << 16) | (g << 8) | b; }
}
