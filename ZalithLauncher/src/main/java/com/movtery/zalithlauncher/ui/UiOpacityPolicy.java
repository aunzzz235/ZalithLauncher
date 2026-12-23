package com.movtery.zalithlauncher.ui;

/** UI panel opacity is an absolute percentage; text and icon alpha are independent. */
public final class UiOpacityPolicy {
    private UiOpacityPolicy() {}

    public static int alpha(int percent) {
        return Math.round(Math.max(0, Math.min(100, percent)) * 255f / 100f);
    }
}
