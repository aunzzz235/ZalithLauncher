package com.movtery.zalithlauncher.launch;

/** Minecraft's native graphics API is separate from the Android renderer/GL translation layer. */
public final class GraphicsApiPolicy {
    public static final String FOLLOW = "follow";
    public static final String OPENGL = "opengl";
    public static final String FIRST_OPENGL = "first_opengl";
    public static final String VULKAN = "vulkan";
    public static final String OPTION = "preferredGraphicsBackend";

    private GraphicsApiPolicy() {}

    /** options.txt contains a JSON string. Accept legacy unquoted values too. */
    public static String parse(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        return OPENGL.equals(value) || VULKAN.equals(value) ? value : null;
    }

    /** Automatic modes use OpenGL when Iris is detected; an explicit Vulkan choice is respected. */
    public static String effectiveMode(String mode, boolean hasIris) {
        return hasIris && (FOLLOW.equals(mode) || FIRST_OPENGL.equals(mode)) ? OPENGL : mode;
    }

    public static String resolve(String mode, String rawOption, boolean supportsVulkan) {
        String existing = parse(rawOption);
        String selected;
        if (OPENGL.equals(mode)) selected = OPENGL;
        else if (VULKAN.equals(mode)) selected = VULKAN;
        else if (existing != null) selected = existing;
        else selected = OPENGL; // Safe launcher-side default before Minecraft writes its preference.
        return VULKAN.equals(selected) && !supportsVulkan ? OPENGL : selected;
    }

    /** Follow mode does not invent a game preference; unsupported known Vulkan still falls back. */
    public static boolean shouldWrite(String mode, String rawOption, String backend) {
        if (FOLLOW.equals(mode) && parse(rawOption) == null) return false;
        return !encode(backend).equals(rawOption);
    }

    public static String encode(String backend) {
        return "\"" + backend + "\"";
    }
}
