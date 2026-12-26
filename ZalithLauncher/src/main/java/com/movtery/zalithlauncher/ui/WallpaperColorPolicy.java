package com.movtery.zalithlauncher.ui;

/** Small, deterministic color extraction and tonal roles; independent of Android for host tests. */
public final class WallpaperColorPolicy {
    private WallpaperColorPolicy() {}
    public static final class Theme {
        public final int accent, panel, active, outline, playStart, playEnd, text, secondary;
        private Theme(int accent, int panel, int active, int outline, int playStart, int playEnd, int text, int secondary) {
            this.accent = accent;
            this.panel = panel;
            this.active = active;
            this.outline = outline;
            this.playStart = playStart;
            this.playEnd = playEnd;
            this.text = text;
            this.secondary = secondary;
        }
    }

    public static Theme fixed(int accent) {
        double[] hsl = hsl(accent);
        return tones(hsl[0], hsl[1] < .12 ? 0 : .58, accent);
    }

    public static Theme fromPixels(int[] pixels) {
        if (pixels == null || pixels.length == 0) return fixed(0xff65b8ff);
        final int bins = 24;
        double[] weight = new double[bins], sin = new double[bins], cos = new double[bins];
        int visible = 0, colored = 0;
        for (int pixel : pixels) {
            if ((pixel >>> 24) < 128) continue;
            visible++;
            double[] hsl = hsl(pixel);
            double h = hsl[0], s = hsl[1], l = hsl[2];
            // Ignore shadows, highlights and grays when choosing a hue.
            if (s < .16 || l < .09 || l > .94) continue;
            colored++;
            int bin = Math.min(bins - 1, (int) (h * bins / 360));
            double w = .45 + .55 * s;
            weight[bin] += w;
            sin[bin] += w * Math.sin(Math.toRadians(h));
            cos[bin] += w * Math.cos(Math.toRadians(h));
        }
        if (visible == 0) return fixed(0xff65b8ff);
        // A genuinely monochrome wallpaper gets a neutral theme, not an unrelated blue.
        if (colored < visible * .12) return tones(0, 0, rgb(0, 0, .76));
        int winner = 0;
        double best = -1;
        for (int i = 0; i < bins; i++) {
            double score = weight[i] + .65 * (weight[(i + bins - 1) % bins] + weight[(i + 1) % bins]);
            if (score > best) { best = score; winner = i; }
        }
        double x = cos[winner], y = sin[winner];
        for (int offset : new int[]{-1, 1}) {
            int i = (winner + bins + offset) % bins;
            x += .65 * cos[i];
            y += .65 * sin[i];
        }
        double hue = (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
        return tones(hue, .58, rgb(hue, .68, .75));
    }

    private static Theme tones(double hue, double saturation, int accent) {
        double surfaceHue = coolSurfaceHue(hue, saturation);
        return new Theme(accent, rgb(surfaceHue, saturation * .32, .20), rgb(surfaceHue, saturation * .86, .29),
            rgb(surfaceHue, saturation * .75, .52), rgb(surfaceHue, saturation, .27), rgb(surfaceHue, saturation * .85, .22), 0xFFF2F5FA, 0xFFBDCAD8);
    }

    // A warm wallpaper can still drive the accent. Keep red/orange/brown card fills slate-blue.
    private static double coolSurfaceHue(double hue, double saturation) {
        return saturation > .01 && (hue < 55 || hue >= 330) ? 216 : hue;
    }

    /** Convert the wallpaper palette to light surfaces with dark, readable content. */
    public static Theme light(Theme dark) {
        double[] hsl = hsl(dark.accent);
        double hue = hsl[0], sat = hsl[1] < .12 ? 0 : .56;
        double surfaceHue = coolSurfaceHue(hue, sat);
        return new Theme(rgb(hue, sat, .26), rgb(surfaceHue, sat * .38, .91),
            rgb(surfaceHue, sat * .72, .82), rgb(surfaceHue, sat * .65, .49),
            rgb(surfaceHue, sat * .76, .84), rgb(surfaceHue, sat * .64, .77),
            rgb(surfaceHue, sat * .25, .12), rgb(surfaceHue, sat * .32, .24));
    }

    private static double[] hsl(int c) {
        double r = ((c >>> 16) & 255) / 255.0, g = ((c >>> 8) & 255) / 255.0, b = (c & 255) / 255.0;
        double hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
        double d = hi - lo, l = (hi + lo) / 2, h = 0, s = 0;
        if (d > 0) {
            s = d / (1 - Math.abs(2 * l - 1));
            if (hi == r) h = (g - b) / d;
            else if (hi == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h = (h * 60 + 360) % 360;
        }
        return new double[]{h, s, l};
    }

    private static int rgb(double h, double s, double l) {
        double c = (1 - Math.abs(2 * l - 1)) * s;
        double x = c * (1 - Math.abs(h / 60 % 2 - 1)), m = l - c / 2;
        double r = 0, g = 0, b = 0;
        if (h < 60) { r = c; g = x; }
        else if (h < 120) { r = x; g = c; }
        else if (h < 180) { g = c; b = x; }
        else if (h < 240) { g = x; b = c; }
        else if (h < 300) { r = x; b = c; }
        else { r = c; b = x; }
        return 0xff000000 | ((int) Math.round((r + m) * 255) << 16)
            | ((int) Math.round((g + m) * 255) << 8) | (int) Math.round((b + m) * 255);
    }
}
