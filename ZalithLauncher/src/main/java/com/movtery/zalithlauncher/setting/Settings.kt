package com.movtery.zalithlauncher.setting

import androidx.annotation.CheckResult
import android.util.AtomicFile
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.movtery.zalithlauncher.event.single.SettingsChangeEvent
import com.movtery.zalithlauncher.feature.log.Logging
import com.movtery.zalithlauncher.setting.unit.AbstractSettingUnit
import com.movtery.zalithlauncher.utils.path.PathManager
import net.kdt.pojavlaunch.Tools
import org.greenrobot.eventbus.EventBus
import java.io.FileNotFoundException
import java.lang.reflect.Type
import java.util.concurrent.ConcurrentHashMap

class Settings {
    companion object {
        private val GSON: Gson = GsonBuilder().disableHtmlEscaping().create()

        private val settingsLock = Any()
        @Volatile private var settingsMap = ConcurrentHashMap<String, SettingAttribute>()

        private fun refreshSettingsMap(): Map<String, SettingAttribute> {
            return try {
                val jsonString = AtomicFile(PathManager.FILE_SETTINGS).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
                val listType: Type = object : TypeToken<List<SettingAttribute>>() {}.type
                GSON.fromJson<List<SettingAttribute>>(jsonString, listType)?.associateBy { it.key } ?: emptyMap()
            } catch (_: FileNotFoundException) {
                emptyMap()
            } catch (e: Exception) {
                Logging.e("Settings", "Failed to refresh settings: ${Tools.printToString(e)}")
                settingsMap
            }
        }

        fun refreshSettings() {
            synchronized(settingsLock) {
                settingsMap = ConcurrentHashMap(refreshSettingsMap())
            }
        }
    }

    class Manager private constructor() {
        companion object {
            /**
             * 在启动器设置中获取键对应的值
             */
            fun <T> getValue(key: String, defaultValue: T, parser: (String) -> T?): T {
                return settingsMap[key]?.value?.let { parser(it) } ?: defaultValue
            }

            /**
             * 检查启动器设置中，是否存在某个键
             */
            @JvmStatic
            fun contains(key: String): Boolean {
                return settingsMap.containsKey(key)
            }

            /**
             * 在启动器设置中存入键值
             */
            @JvmStatic
            @CheckResult
            fun put(key: String, value: Any) = SettingBuilder().put(key, value)
        }

        class SettingBuilder {
            private val valueMap = ConcurrentHashMap<String, Any>()

            /**
             * 在启动器设置中存入键值
             */
            @CheckResult
            fun put(key: String, value: Any): SettingBuilder {
                valueMap[key] = value
                return this
            }

            /**
             * 在启动器设置中存入键值
             * @param unit 设置单元
             */
            @CheckResult
            fun put(unit: AbstractSettingUnit<*>, value: Any): SettingBuilder {
                return put(unit.key, value)
            }

            fun save() {
                val saved = synchronized(settingsLock) {
                    // Snapshot inside the lock: adjacent slider/setting saves cannot lose changes.
                    val newSettings = ConcurrentHashMap(settingsMap)
                    valueMap.forEach { (key, value) ->
                        newSettings[key] = SettingAttribute(key, value.toString())
                    }
                    runCatching {
                        val settingsFile = PathManager.FILE_SETTINGS
                        settingsFile.parentFile?.mkdirs()
                        val atomic = AtomicFile(settingsFile)
                        val stream = atomic.startWrite()
                        try {
                            stream.write(GSON.toJson(newSettings.values.toList()).toByteArray(Charsets.UTF_8))
                            atomic.finishWrite(stream)
                        } catch (e: Exception) {
                            atomic.failWrite(stream)
                            throw e
                        }
                        settingsMap = newSettings
                    }.onFailure { e ->
                        Logging.e("SettingBuilder", "Save failed!", e)
                    }.isSuccess
                }
                if (saved) EventBus.getDefault().post(SettingsChangeEvent())
            }
        }
    }

    private class SettingAttribute(
        var key: String = "",
        var value: String? = null
    )
}