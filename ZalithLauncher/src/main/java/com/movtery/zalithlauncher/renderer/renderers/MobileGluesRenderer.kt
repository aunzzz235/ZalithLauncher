/*
 * Adapted from Zalith Launcher 2 MobileGluesRenderer.kt
 * Copyright (C) 2025-2026 MovTery and contributors. GPL-3.0-or-later.
 */
package com.movtery.zalithlauncher.renderer.renderers

import com.movtery.zalithlauncher.renderer.RendererInterface
import com.movtery.zalithlauncher.utils.path.PathManager
import java.io.File

/** The SDL Vulkan option keeps MobileGlues available for Minecraft's GL fallback. */
class MobileGluesRenderer(val preferVulkan: Boolean = false) : RendererInterface {
    override fun getRendererId() = "opengles3_mobileglues"
    override fun getUniqueIdentifier() = if (preferVulkan) VULKAN else MOBILEGLUES
    override fun getRendererName() = if (preferVulkan) "Vulkan (SDL3)" else "MobileGlues"
    override fun getRendererLibrary() = "libmobileglues.so"
    override fun getRendererEGL() = getRendererLibrary()
    override fun getDlopenLibrary() = lazy { emptyList<String>() }
    override fun getRendererEnv() = lazy {
        val config = File(PathManager.DIR_FILE, "mobileglues").apply { mkdirs() }
        mapOf(
            "LIBGL_ES" to "3",
            "LIBGL_EGL" to getRendererLibrary(),
            "MG_DIR_PATH" to config.absolutePath
        )
    }

    companion object {
        const val MOBILEGLUES = "acaf8100-bbaf-4d68-b30d-38bf42fcd640"
        const val VULKAN = "e35b2a97-ffa7-47df-bbb9-61651c5bfaa5"
    }
}
