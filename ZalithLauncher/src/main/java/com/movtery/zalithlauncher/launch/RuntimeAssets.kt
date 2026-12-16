/*
 * ZzZ Launcher, adapted from Zalith Launcher 2 Launcher.kt and LaunchArgs.kt.
 * Copyright (C) 2025-2026 MovTery and contributors. GPL-3.0-or-later.
 */
package com.movtery.zalithlauncher.launch

import android.content.Context
import com.movtery.zalithlauncher.utils.path.PathManager
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Load only the chosen ABI and LWJGL generation in the private game process. */
class RuntimeAssets(context: Context, val profile: RuntimeProfile) {
    private val assets = context.assets
    private val root = File(context.filesDir, "app_runtime")
    private val checksums = assets.open("app_runtime/sha256.txt").bufferedReader().useLines { lines ->
        lines.associate { it.substringAfter("  ") to it.substringBefore("  ") }
    }
    private val folder = "lwjgl/${profile.lwjgl}"
    val natives = File(root, "$folder/natives/arm64-v8a")
    val jna = profile.jna?.let { "jna/$it/libjnidispatch.so" }
        ?.takeIf { checksums.containsKey(it) }?.let { verified(it).parentFile }

    val classpath: String
    init {
        val nativeFiles = checksums.keys.filter { it.startsWith("$folder/natives/arm64-v8a/") }
        check(nativeFiles.contains("$folder/natives/arm64-v8a/liblwjgl.so"))
        nativeFiles.forEach { verified(it) }
        val jars = checksums.keys.filter { it.startsWith("$folder/") && it.endsWith(".jar") }
            .map { File(it).name }.filter { profile.jarOrder(it) >= 0 }
            .sortedWith(compareBy({ profile.jarOrder(it) }, { it }))
        check(jars.size >= 2 && profile.jarOrder(jars[0]) == 0 && profile.jarOrder(jars[1]) == 1)
        classpath = jars.joinToString(":") { verified("$folder/$it").absolutePath }
    }

    fun libraryPath(downloaded: File): String = listOfNotNull(
        natives.absolutePath, jna?.absolutePath, downloaded.takeIf { it.isDirectory }?.absolutePath,
        PathManager.DIR_NATIVE_LIB
    ).joinToString(":")

    private fun verified(path: String): File {
        val file = File(root, path)
        val expected = checksums.getValue(path)
        if (file.isFile && digest(file) == expected) return file
        file.parentFile!!.mkdirs()
        val temp = File.createTempFile("install-", ".tmp", file.parentFile)
        try {
            assets.open("app_runtime/$path").use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            check(digest(temp) == expected) { "Corrupt runtime component: $path" }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
        return file
    }

    private fun digest(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                md.update(buffer, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
