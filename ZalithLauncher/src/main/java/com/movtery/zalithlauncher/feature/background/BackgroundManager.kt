package com.movtery.zalithlauncher.feature.background

import android.content.Context
import android.os.Looper
import android.util.AtomicFile
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.signature.ObjectKey
import com.movtery.zalithlauncher.InfoDistributor
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.feature.log.Logging
import com.movtery.zalithlauncher.utils.path.PathManager
import com.movtery.zalithlauncher.utils.file.FileTools.Companion.mkdirs
import com.movtery.zalithlauncher.utils.image.ImageUtils.Companion.isImage
import net.kdt.pojavlaunch.Tools
import java.io.File
import java.io.FileNotFoundException
import java.util.Properties

object BackgroundManager {
    private val FILE_BACKGROUND_PROPERTIES: File = File(PathManager.DIR_DATA, "background.properties")
    const val NULL: String = "null"

    private val defaultProperties: Properties
        get() {
            val properties = Properties()
            properties.setProperty(BackgroundType.MAIN_MENU.name, NULL)
            properties.setProperty(BackgroundType.CUSTOM_CONTROLS.name, NULL)
            properties.setProperty(BackgroundType.IN_GAME.name, NULL)
            return properties
        }

    val properties: Properties
        @Synchronized get() {
            val result = defaultProperties
            try {
                AtomicFile(FILE_BACKGROUND_PROPERTIES).openRead().bufferedReader(Charsets.UTF_8).use { result.load(it) }
            } catch (_: FileNotFoundException) {
                // First launch: keep the default selections.
            } catch (e: Exception) {
                Logging.e("BackgroundManager", "Could not read background settings", e)
            }
            return result
        }

    @JvmStatic
    fun setBackgroundImage(
        context: Context,
        backgroundType: BackgroundType,
        backgroundView: ImageView,
        callback: CallbackDrawableImageViewTarget.Callback? = null
    ) {
        // Keep Zalith 1's custom-image priority and center crop. Cancel the prior
        // request BEFORE setting the fallback so a reset cannot be undone by Glide.
        val requests = Glide.with(context)
        requests.clear(backgroundView)
        val fallback = if (backgroundType == BackgroundType.MAIN_MENU) R.drawable.z3_wallpaper_art
            else R.color.background_app
        val fallbackDrawable = ContextCompat.getDrawable(context, fallback)
        backgroundView.setImageDrawable(fallbackDrawable)

        val backgroundImage = getBackgroundImage(backgroundType) ?: run {
            callback?.callback(false)
            return
        }

        val width = backgroundView.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
        val height = backgroundView.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels
        val request = requests.load(backgroundImage)
            .signature(ObjectKey("${backgroundImage.lastModified()}:${backgroundImage.length()}"))
            .placeholder(fallbackDrawable)
            .error(fallbackDrawable)
            .override(width.coerceIn(1, 2560), height.coerceIn(1, 2560))
        // Launcher theme samples the visible drawable with a software Canvas.
        if (backgroundType == BackgroundType.MAIN_MENU) request.disallowHardwareConfig()
        when (backgroundView.scaleType) {
            ImageView.ScaleType.FIT_CENTER, ImageView.ScaleType.FIT_START, ImageView.ScaleType.FIT_END -> request.fitCenter()
            ImageView.ScaleType.FIT_XY -> request.dontTransform()
            else -> request.centerCrop()
        }.into(CallbackDrawableImageViewTarget(backgroundView, callback))
    }

    @JvmStatic
    fun clearBackgroundImage(backgroundView: ImageView) {
        val clear = Runnable {
            Glide.with(backgroundView).clear(backgroundView)
            backgroundView.background = null
            backgroundView.setImageDrawable(null)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) clear.run()
        else backgroundView.post(clear)
    }

    @JvmStatic
    fun hasBackgroundImage(backgroundType: BackgroundType): Boolean = getBackgroundImage(backgroundType) != null

    fun getBackgroundImage(backgroundType: BackgroundType): File? {
        val name = properties.getProperty(backgroundType.name) ?: return null
        if (name == NULL || name.isBlank() || name != File(name).name) return null
        val image = File(PathManager.DIR_BACKGROUND, name)
        return image.takeIf { it.isFile && isImage(it) }
    }

    @Synchronized
    private fun saveProperties(properties: Properties): Boolean {
        PathManager.DIR_BACKGROUND.apply { if (!exists()) mkdirs(this) }
        FILE_BACKGROUND_PROPERTIES.parentFile?.mkdirs()
        val atomic = AtomicFile(FILE_BACKGROUND_PROPERTIES)
        return try {
            val stream = atomic.startWrite()
            try {
                properties.store(stream, "${InfoDistributor.APP_NAME} Background Properties File")
                atomic.finishWrite(stream)
            } catch (e: Exception) {
                atomic.failWrite(stream)
                throw e
            }
            true
        } catch (e: Exception) {
            Logging.e("BackgroundManager", "Could not save background settings", e)
            false
        }
    }

    /** Update one tab without discarding the selections from the other tabs. */
    @Synchronized
    fun setSelection(type: BackgroundType, name: String): Boolean {
        val current = properties
        current.setProperty(type.name, name)
        return saveProperties(current)
    }

    @Synchronized
    fun saveProperties(map: Map<BackgroundType, String>) : Boolean {
        val current = properties
        map.forEach { (type, name) -> current.setProperty(type.name, name) }
        return saveProperties(current)
    }
}
