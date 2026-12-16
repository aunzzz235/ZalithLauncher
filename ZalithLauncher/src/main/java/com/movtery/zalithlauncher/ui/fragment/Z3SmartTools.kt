package com.movtery.zalithlauncher.ui.fragment

import android.app.ActivityManager
import android.content.Context
import androidx.appcompat.app.AlertDialog
import com.movtery.zalithlauncher.feature.version.VersionsManager
import com.movtery.zalithlauncher.renderer.Renderers
import com.movtery.zalithlauncher.renderer.renderers.MobileGluesRenderer
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.path.PathManager
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import java.io.File
import java.io.RandomAccessFile

/** On-demand local utilities. No background polling, telemetry or extra dependencies. */
object Z3SmartTools {
    @JvmStatic fun show(context: Context) {
        AlertDialog.Builder(context).setTitle("Z3 Smart Tools")
            .setItems(arrayOf("Smart RAM & Java", "Renderer advisor", "Crash assistant", "Clean metadata cache")) { _, i ->
                when(i) { 0 -> performance(context); 1 -> renderer(context); 2 -> crash(context); 3 -> clean(context) }
            }.show()
    }
    private fun performance(context: Context) {
        val total=Tools.getTotalDeviceMemory(context)
        val base=LauncherPreferences.findBestRAMAllocation(context)
        val info=ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        val available=(info.availMem/1048576L).toInt()
        val recommended=if(available>1024) minOf(base,available-512) else base
        val current=AllSettings.ramAllocation.value.getValue()
        val version=VersionsManager.getCurrentVersion()
        val requiredJava=runCatching { if(version!=null) Tools.getVersionInfo(version).javaVersion?.majorVersion else null }.getOrNull()
        val message="Device RAM: ${total} MB\nAvailable now: ${available} MB\nCurrent heap: ${current} MB\nSuggested heap: ${recommended} MB\nJava requirement: ${requiredJava ?: "Read from selected version at launch"}\n\nThe automatic runtime selector uses game metadata. Existing per-version overrides may take priority. A larger heap does not necessarily improve FPS."
        AlertDialog.Builder(context).setTitle("Smart RAM & Java").setMessage(message)
            .setPositiveButton("Apply RAM + auto Java"){_,_-> AllSettings.ramAllocation.value.put(recommended).save();AllSettings.selectRuntimeMode.put("auto").save() }
            .setNegativeButton(android.R.string.cancel,null).show()
    }
    private fun renderer(context: Context) {
        val list=Renderers.getCompatibleRenderers(context).first
        val current=VersionsManager.getCurrentVersion()?.getRenderer() ?: AllSettings.renderer.getValue()
        val names=list.rendererNames
        val ids=list.rendererIdentifier
        val currentIndex=ids.indexOf(current)
        val alternative=ids.indexOf(MobileGluesRenderer.MOBILEGLUES)
        val message="Current: ${names.getOrNull(currentIndex) ?: current}\nVulkan API detected: ${Tools.checkVulkanSupport(context.packageManager)}\n\nKeep the renderer that already works. MobileGlues is a candidate for newer versions; Vulkan and Zink depend on driver compatibility. These are suggestions, not benchmark results. Per-version overrides are preserved."
        val builder=AlertDialog.Builder(context).setTitle("Renderer advisor").setMessage(message).setNegativeButton(android.R.string.cancel,null)
        if(alternative>=0 && current!=ids[alternative])builder.setPositiveButton("Set global MobileGlues"){_,_->AllSettings.renderer.put(ids[alternative]).save()}
        builder.show()
    }
    private fun crash(context: Context){
        val game=VersionsManager.getCurrentVersion()?.getGameDir()
        val logs=mutableListOf<File>()
        if(game!=null){logs.add(File(game,"logs/latest.log"));logs.add(File(game,"latest_game.log"))}
        logs.add(File(PathManager.DIR_GAME_HOME,"latest_game.log"))
        File(PathManager.DIR_LAUNCHER_LOG).listFiles()?.filter{it.isFile && it.name.endsWith(".txt")}?.let{logs.addAll(it)}
        val source=logs.filter{it.isFile}.maxByOrNull{it.lastModified()}
        val report=runCatching {
            if(source==null) "No local log found. Launch Minecraft or use Share logs."
            else {
                val log=RandomAccessFile(source,"r").use{f->val n=minOf(f.length(),262144L).toInt();val bytes=ByteArray(n);f.seek(f.length()-n);f.readFully(bytes);String(bytes,Charsets.UTF_8).lowercase(java.util.Locale.ROOT)}
                val notes=mutableListOf<String>()
                if("outofmemoryerror" in log || "could not reserve enough space" in log)notes.add("Memory allocation failure: close other apps and review heap size.")
                if("unsupportedclassversionerror" in log)notes.add("Java version mismatch: enable automatic runtime selection.")
                if("mixinapplyerror" in log || "incompatible mod" in log || "mod resolution" in log)notes.add("Mod or dependency conflict: check loader and mod versions.")
                if("egl_bad" in log || "failed to create window" in log || "vk_error" in log || "glfw error" in log)notes.add("Graphics initialization error: check the selected renderer and driver.")
                if("unsatisfiedlinkerror" in log)notes.add("Native library loading problem: check runtime and renderer compatibility.")
                if("sigsegv" in log || "fatal error has been detected" in log)notes.add("Native crash: share the log for diagnosis; the cause cannot be established automatically.")
                "Log: ${source.name}\n\n"+if(notes.isEmpty())"No recognized error pattern in the last 256 KiB. Share logs for further diagnosis." else notes.joinToString("\n\n")
            }
        }.getOrElse{"Could not read log."}
        AlertDialog.Builder(context).setTitle("Crash assistant").setMessage(report).setPositiveButton(android.R.string.ok,null).show()
    }
    private fun clean(context: Context) {
        AlertDialog.Builder(context).setTitle("Clean metadata cache")
            .setMessage("Clear only cached text and add-on metadata. Worlds, mods, runtimes, accounts and configuration remain untouched. Do this only when no downloads are running.")
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton("Clear"){_,_->
                if(ProgressKeeper.getTaskCount()!=0) {
                    android.widget.Toast.makeText(context,"Wait for active tasks to finish.",android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    val dirs=listOf(File(PathManager.DIR_CACHE_STRING),File(PathManager.DIR_ADDONS_INFO_CACHE))
                    val ok=runCatching {
                        val root=context.cacheDir.canonicalFile
                        for(dir in dirs){if(dir.canonicalFile.parentFile!=root || java.nio.file.Files.isSymbolicLink(dir.toPath())) throw java.io.IOException("Unsafe cache path"); if(dir.isDirectory)org.apache.commons.io.FileUtils.cleanDirectory(dir)}
                    }.isSuccess
                    android.widget.Toast.makeText(context,if(ok)"Metadata cache cleared" else "Could not clear cache safely",android.widget.Toast.LENGTH_SHORT).show()
                }
            }.show()
    }
}
