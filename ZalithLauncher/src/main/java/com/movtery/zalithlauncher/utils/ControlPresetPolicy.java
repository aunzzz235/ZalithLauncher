package com.movtery.zalithlauncher.utils;

import java.io.File;
import java.util.Locale;

/** Only seed a stock control layout when no user layout is present. */
public final class ControlPresetPolicy {
    private ControlPresetPolicy() {}

    public static boolean shouldInstallDefault(File directory) {
        if (!directory.exists()) return true;
        File[] entries = directory.listFiles();
        if (entries == null) return false; // Storage permission/IO failure is not an empty directory.
        for (File entry : entries) {
            if (entry.isFile() && entry.getName().toLowerCase(Locale.ROOT).endsWith(".json")) return false;
        }
        return true;
    }
}
