import com.movtery.zalithlauncher.ui.WallpaperColorPolicy;
import java.util.Arrays;

public final class WallpaperColorPolicyTest {
    private static int[] solid(int color) {
        int[] pixels = new int[100]; Arrays.fill(pixels, color); return pixels;
    }
    private static int r(int c) { return (c >>> 16) & 255; }
    private static int g(int c) { return (c >>> 8) & 255; }
    private static int b(int c) { return c & 255; }
    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static double linear(int c) {
        double v = c / 255.0;
        return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4);
    }
    private static double luminance(int c) { return .2126 * linear(r(c)) + .7152 * linear(g(c)) + .0722 * linear(b(c)); }
    private static double contrast(int a, int b) { double x = luminance(a), y = luminance(b); return (Math.max(x,y)+.05)/(Math.min(x,y)+.05); }
    private static double contrastWhite(int c) {
        return 1.05 / (.05 + .2126 * linear(r(c)) + .7152 * linear(g(c)) + .0722 * linear(b(c)));
    }
    public static void main(String[] args) {
        int[] mixed = solid(0xff648b55);
        Arrays.fill(mixed, 0, 15, 0xffff1828);
        WallpaperColorPolicy.Theme green = WallpaperColorPolicy.fromPixels(mixed);
        require(g(green.accent) > r(green.accent) && g(green.playStart) > b(green.playStart), "green follows dominant color");
        WallpaperColorPolicy.Theme red = WallpaperColorPolicy.fromPixels(solid(0xffd43d36));
        require(r(red.accent) > g(red.accent), "red wallpaper keeps its accent");
        require(b(red.panel) > r(red.panel) && b(red.playEnd) > r(red.playEnd), "warm surfaces remain slate-blue");
        WallpaperColorPolicy.Theme lightRed = WallpaperColorPolicy.light(red);
        require(b(lightRed.panel) > r(lightRed.panel), "warm light mode surfaces remain cool");
        WallpaperColorPolicy.Theme brown = WallpaperColorPolicy.fromPixels(solid(0xff965738));
        require(b(brown.panel) > r(brown.panel) && b(brown.active) > r(brown.active), "brown wallpaper does not create red cards");
        WallpaperColorPolicy.Theme purple = WallpaperColorPolicy.fromPixels(solid(0xff9b36d4));
        require(b(purple.accent) > g(purple.accent) && r(purple.playStart) > g(purple.playStart), "purple tones");
        WallpaperColorPolicy.Theme gray = WallpaperColorPolicy.fromPixels(solid(0xff777777));
        require(r(gray.accent) == g(gray.accent) && g(gray.panel) == b(gray.panel), "grayscale stays neutral");
        require(WallpaperColorPolicy.fromPixels(solid(0x00000000)).accent == 0xff65b8ff, "transparent fallback");
        require(WallpaperColorPolicy.fixed(0xffbe9bff).accent == 0xffbe9bff, "manual accent preserved");
        for (int rr = 0; rr < 256; rr += 17) for (int gg = 0; gg < 256; gg += 17) for (int bb = 0; bb < 256; bb += 17) {
            WallpaperColorPolicy.Theme t = WallpaperColorPolicy.fromPixels(new int[]{0xff000000 | rr << 16 | gg << 8 | bb});
            require(contrastWhite(t.panel) >= 4.5 && contrastWhite(t.playStart) >= 4.5 && contrastWhite(t.playEnd) >= 4.5, "white text contrast on opaque theme");
            WallpaperColorPolicy.Theme light = WallpaperColorPolicy.light(t);
            require(luminance(light.panel) > luminance(t.panel) && contrast(light.panel, light.text) >= 4.5 && contrast(light.playEnd, light.text) >= 4.5 && contrast(light.panel, light.accent) >= 4.5, "light mode bright surface and dark text");
            require(contrast(t.panel, t.accent) >= 3.0, "dark mode accent");
        }
        System.out.println("PASS wallpaper color extraction, neutral and transparent images, manual modes, tonal contrast");
    }
}
