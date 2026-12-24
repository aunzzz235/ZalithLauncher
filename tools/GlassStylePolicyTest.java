import com.movtery.zalithlauncher.ui.GlassStylePolicy;
import java.util.Arrays;

public final class GlassStylePolicyTest {
    public static void main(String[] args) {
        int opacity = 204;
        if (GlassStylePolicy.tintAlpha(opacity) < 60 || GlassStylePolicy.tintAlpha(opacity) > 100 ||
            GlassStylePolicy.tintAlpha(255) >= 128 || GlassStylePolicy.blurAlpha(0) != 0 ||
            GlassStylePolicy.strokeAlpha(0) != 0 || GlassStylePolicy.contentPanelAlpha(255) >= 255)
            throw new AssertionError("Glass must remain visibly translucent, including at 80% and 100%");
        int previous = -1;
        for (int p = 0; p <= 255; p++) {
            int current = GlassStylePolicy.tintAlpha(p);
            if (current < previous) throw new AssertionError("Slider is not monotonic");
            previous = current;
        }
        int[] uniform = new int[24]; Arrays.fill(uniform, 0xff997755);
        if (!Arrays.equals(uniform, GlassStylePolicy.blur(uniform, 6, 4, 3)))
            throw new AssertionError("Uniform colors changed");
        int[] edge = {0xff000000, 0xffffffff, 0xff000000};
        int[] blurred = GlassStylePolicy.blur(edge, 3, 1, 1);
        for (int color : blurred) if ((color & 255) != 85)
            throw new AssertionError("Unexpected blur result");
        if (!Arrays.equals(edge, GlassStylePolicy.blur(edge, 3, 1, 0)))
            throw new AssertionError("Zero radius blur");
        System.out.println("PASS glass strength, transparency, blur edge handling and uniform colors");
    }
}
