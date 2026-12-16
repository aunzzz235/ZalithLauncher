/*
 * Adapted from Zalith Launcher 2 LaunchArgs.kt and JnaNatives.kt.
 * Copyright (C) 2025-2026 MovTery and contributors. GPL-3.0-or-later.
 */
package com.movtery.zalithlauncher.launch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Manifest policy shared by vanilla, inherited profiles and the host smoke tests. */
public final class RuntimeProfile {
    private static final Pattern CORE = Pattern.compile(
            "org[.]lwjgl(?:[.]lwjgl)?:lwjgl:([0-9]+)[.]([0-9]+)[.]([0-9]+)(?:[-+].*)?");
    private static final Pattern JNA = Pattern.compile(
            "net[.]java[.]dev[.]jna:jna:([0-9]+[.][0-9]+[.][0-9]+)(?:-mojang)?");

    public final String lwjgl;
    public final String jna;
    public final boolean legacy;
    public final boolean sdl;
    public final int javaMajor;

    public RuntimeProfile(Iterable<String> coordinates, int requestedJava) {
        boolean modern = false, lwjgl2 = false, hasSdl = false;
        String jnaVersion = null;
        for (String name : coordinates) {
            if (name == null) continue;
            Matcher core = CORE.matcher(name);
            if (core.matches()) {
                int major = Integer.parseInt(core.group(1));
                int minor = Integer.parseInt(core.group(2));
                int patch = Integer.parseInt(core.group(3));
                lwjgl2 = major == 2;
                modern = major > 3 || (major == 3 && (minor > 4 || (minor == 4 && patch >= 1)));
            }
            if (name.startsWith("org.lwjgl:lwjgl-sdl:") && !name.contains(":natives-")) hasSdl = true;
            Matcher jnaMatch = JNA.matcher(name);
            if (jnaMatch.matches()) jnaVersion = jnaMatch.group(1);
        }
        sdl = hasSdl;
        legacy = lwjgl2 && !hasSdl;
        lwjgl = modern || sdl ? "3.4.1" : "3.3.3";
        jna = jnaVersion;
        javaMajor = Math.max(requestedJava, sdl ? 25 : 8);
    }

    public static boolean isMali(String renderer) {
        if (renderer == null) return false;
        String value = renderer.toLowerCase(Locale.ROOT);
        return value.contains("mali") || value.contains("immortalis");
    }

    public int jarOrder(String name) {
        if (name.equals("lwjgl.jar")) return 0;
        if (name.equals("lwjgl-" + lwjgl + "-merged-modules.jar")) return 1;
        if (name.equals("lwjgl-lwjglx.jar")) return legacy ? 3 : -1;
        return 2;
    }

    // ZL1 supplies -cp separately. Keep all other JVM switches, including Java 25 exports.
    public static List<String> jvmArguments(List<String> args, String libraryPath, String cache) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if ((arg.equals("-cp") || arg.equals("-classpath") || arg.equals("--class-path"))
                    && i + 1 < args.size() && args.get(i + 1).equals("${classpath}")) {
                i++;
                continue;
            }
            if (arg.startsWith("-Djava.library.path=")) continue;
            if (arg.startsWith("-Djna.tmpdir=") || arg.startsWith("-Dio.netty.native.workdir=")
                    || arg.startsWith("-Dorg.lwjgl.system.SharedLibraryExtractPath=")) {
                arg = arg.replace("${natives_directory}", cache);
            }
            result.add(arg);
        }
        result.add("-Djava.library.path=" + libraryPath);
        return result;
    }
}
