package com.movtery.zalithlauncher.utils

import android.content.Context
import com.movtery.zalithlauncher.utils.path.PathManager
import net.kdt.pojavlaunch.Tools
import java.io.File
import java.io.IOException

class CopyDefaultFromAssets {
    companion object {
        @JvmStatic
        @Synchronized
        @Throws(IOException::class)
        fun copyFromAssets(context: Context?) {
            if (context == null) return
            // A clean install gets exactly one stock layout, default.json.
            // Do not re-import the same preset on the next startup, or overwrite user layouts.
            if (ControlPresetPolicy.shouldInstallDefault(File(PathManager.DIR_CTRLMAP_PATH))) {
                Tools.copyAssetFile(context, "default.json", PathManager.DIR_CTRLMAP_PATH, false)
            }
            context.getSharedPreferences("z3_ui", Context.MODE_PRIVATE).edit()
                .putBoolean("z3_control_preset_v1", true).apply()
        }
    }
}
