import com.movtery.zalithlauncher.ui.UiOpacityPolicy;

public final class UiOpacityPolicyTest {
    public static void main(String[] args) {
        if (UiOpacityPolicy.alpha(-1) != 0 || UiOpacityPolicy.alpha(0) != 0
            || UiOpacityPolicy.alpha(80) != 204 || UiOpacityPolicy.alpha(35) != 89 || UiOpacityPolicy.alpha(50) != 128
            || UiOpacityPolicy.alpha(100) != 255 || UiOpacityPolicy.alpha(101) != 255)
            throw new AssertionError("Opacity percentage mapping");
        if (UiOpacityPolicy.DEFAULT_PERCENT != 80 || UiOpacityPolicy.migratedPercent(35) != 80 ||
            UiOpacityPolicy.migratedPercent(60) != 60 || UiOpacityPolicy.migratedPercent(0) != 0)
            throw new AssertionError("Default/migration");
        int previous = -1;
        for (int p = 0; p <= 100; p++) {
            int current = UiOpacityPolicy.alpha(p);
            if (current <= previous) throw new AssertionError("Non-increasing opacity");
            previous = current;
        }
        System.out.println("PASS UI opacity 0–100%, default 80%, migration, endpoints and monotonic mapping");
    }
}
