package com.movtery.zalithlauncher.ui;

/** UI panel opacity is an absolute percentage; text and icon alpha are independent. */
public final class UiOpacityPolicy {
    public static final int DEFAULT_PERCENT = 80;
    private UiOpacityPolicy() {}

    /** Migrate only the old stock 35% value; retain any other deliberate selection. */
    public static int migratedPercent(int previous) {
        return previous == 35 ? DEFAULT_PERCENT : Math.max(0, Math.min(100, previous));
    }

    public static int alpha(int percent) {
        return Math.round(Math.max(0, Math.min(100, percent)) * 255f / 100f);
    }
}
