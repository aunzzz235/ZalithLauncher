package com.movtery.zalithlauncher.utils

import android.content.Context
import com.movtery.zalithlauncher.utils.path.PathManager
import net.kdt.pojavlaunch.Tools
import java.io.File
import java.io.IOException

class CopyDefaultFromAssets {
    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun copyFromAssets(context: Context?) {
            //默认控制布局
            if (checkDirectoryEmpty(PathManager.DIR_CTRLMAP_PATH)) {
                Tools.copyAssetFile(context, "default.json", PathManager.DIR_CTRLMAP_PATH, false)
            } else if (context != null) {
                // Add the new preset once, without overwriting existing layouts or the selected default.
                val prefs = context.getSharedPreferences("z3_ui", Context.MODE_PRIVATE)
                if (!prefs.getBoolean("z3_control_preset_v1", false)) {
                    Tools.copyAssetFile(context, "Z3 Control.json", PathManager.DIR_CTRLMAP_PATH, false)
                    prefs.edit().putBoolean("z3_control_preset_v1", true).apply()
                }
            }
        }

        private fun checkDirectoryEmpty(dir: String?): Boolean {
            val controlDir = dir?.let { File(it) }
            val files = controlDir?.listFiles()
            return files?.isEmpty() ?: true
        }
    }
}
