package com.movtery.zalithlauncher.ui.fragment.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.movtery.anim.AnimPlayer
import com.movtery.anim.animations.Animations
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.databinding.SettingsFragmentLauncherBinding
import com.movtery.zalithlauncher.event.single.PageOpacityChangeEvent
import com.movtery.zalithlauncher.feature.update.UpdateUtils
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.fragment.CustomBackgroundFragment
import com.movtery.zalithlauncher.ui.fragment.FragmentWithAnim
import com.movtery.zalithlauncher.ui.fragment.settings.wrapper.BaseSettingsWrapper
import com.movtery.zalithlauncher.ui.fragment.settings.wrapper.ListSettingsWrapper
import com.movtery.zalithlauncher.ui.fragment.settings.wrapper.SeekBarSettingsWrapper
import com.movtery.zalithlauncher.ui.fragment.settings.wrapper.SwitchSettingsWrapper
import com.movtery.zalithlauncher.utils.CleanUpCache.Companion.start
import com.movtery.zalithlauncher.utils.ZHTools
import net.kdt.pojavlaunch.LauncherActivity
import org.greenrobot.eventbus.EventBus

class LauncherSettingsFragment() : AbstractSettingsFragment(R.layout.settings_fragment_launcher, SettingCategory.LAUNCHER) {
    private lateinit var binding: SettingsFragmentLauncherBinding
    private var parentFragment: FragmentWithAnim? = null

    constructor(parentFragment: FragmentWithAnim?) : this() {
        this.parentFragment = parentFragment
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = SettingsFragmentLauncherBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        binding.z3ThemeOptions.setOnClickListener { (requireActivity() as? LauncherActivity)?.openZ3ThemeOptions() }
        binding.z3WallpaperOptions.setOnClickListener {
            val host = requireActivity()
            val prefs = host.getSharedPreferences("z3_ui", android.content.Context.MODE_PRIVATE)
            val panel = android.widget.LinearLayout(host).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                val pad = (16 * resources.displayMetrics.density).toInt()
                setPadding(pad, pad, pad, pad)
            }
            val fit = android.widget.RadioGroup(host)
            arrayOf("Fill", "Fit", "Stretch").forEachIndexed { index, label ->
                fit.addView(android.widget.RadioButton(host).apply { id = index + 101; text = label })
            }
            fit.check(prefs.getInt("wallpaper_fit", 0).coerceIn(0, 2) + 101)
            panel.addView(fit)
            val label = android.widget.TextView(host).apply { text = "Brightness (20–100%)" }
            val brightness = android.widget.SeekBar(host).apply {
                max = 80
                progress = prefs.getInt("wallpaper_brightness", 100).coerceIn(20, 100) - 20
            }
            panel.addView(label); panel.addView(brightness)
            androidx.appcompat.app.AlertDialog.Builder(host).setTitle(R.string.z3_wallpaper_options).setView(panel)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    prefs.edit().putInt("wallpaper_fit", fit.checkedRadioButtonId - 101).putInt("wallpaper_brightness", brightness.progress + 20).apply()
                    (host as? LauncherActivity)?.refreshZ3Wallpaper()
                }.setNeutralButton("Reset") { _, _ ->
                    val manager = com.movtery.zalithlauncher.feature.background.BackgroundManager
                    if (manager.setSelection(com.movtery.zalithlauncher.feature.background.BackgroundType.MAIN_MENU, manager.NULL)) {
                        prefs.edit().remove("wallpaper_fit").remove("wallpaper_brightness").apply()
                        (host as? LauncherActivity)?.refreshZ3Wallpaper()
                    } else android.widget.Toast.makeText(host, R.string.z3_wallpaper_save_failed, android.widget.Toast.LENGTH_SHORT).show()
                }.setNegativeButton(android.R.string.cancel, null).show()
        }
        binding.z3Orientation.setOnClickListener {
            val host = requireActivity()
            val prefs = host.getSharedPreferences("z3_ui", android.content.Context.MODE_PRIVATE)
            val selected = prefs.getInt("orientation", 1).coerceIn(0, 2)
            androidx.appcompat.app.AlertDialog.Builder(host)
                .setTitle(R.string.z3_orientation)
                .setSingleChoiceItems(arrayOf("Portrait", "Landscape", "Auto"), selected) { dialog, which ->
                    prefs.edit().putInt("orientation", which).apply()
                    (host as? LauncherActivity)?.applyZ3Orientation()
                    dialog.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.checkLibraries,
            binding.checkLibrariesLayout,
            binding.checkLibraries
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.verifyManifest,
            binding.verifyManifestLayout,
            binding.verifyManifest
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.resourceImageCache,
            binding.resourceImageCacheLayout,
            binding.resourceImageCache
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.addFullResourceName,
            binding.addFullResourceNameLayout,
            binding.addFullResourceName
        )

        ListSettingsWrapper(
            context,
            AllSettings.downloadSource,
            binding.downloadSourceLayout,
            binding.downloadSourceTitle,
            binding.downloadSourceValue,
            R.array.download_source_names, R.array.download_source_values
        )

        SeekBarSettingsWrapper(
            context,
            AllSettings.maxDownloadThreads,
            binding.maxDownloadThreadsLayout,
            binding.maxDownloadThreadsTitle,
            binding.maxDownloadThreadsSummary,
            binding.maxDownloadThreadsValue,
            binding.maxDownloadThreads,
            ""
        )

        // Keep the theme labels and values aligned, and apply immediately instead of
        // leaving a light theme label on a dark instance until the next process restart.
        val themeNames = resources.getStringArray(R.array.launcher_theme_names)
        val themeValues = resources.getStringArray(R.array.launcher_theme_values)
        binding.launcherThemeValue.text = themeNames[themeValues.indexOf(AllSettings.launcherTheme.getValue()).coerceAtLeast(0)]
        binding.launcherThemeLayout.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.setting_launcher_theme)
                .setSingleChoiceItems(themeNames, themeValues.indexOf(AllSettings.launcherTheme.getValue())) { dialog, which ->
                    val value = themeValues[which]
                    AllSettings.launcherTheme.put(value).save()
                    binding.launcherThemeValue.text = themeNames[which]
                    dialog.dismiss()
                    androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(when (value) {
                        "light" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                        "dark" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                        else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    })
                }.setNegativeButton(android.R.string.cancel, null).show()
        }

        BaseSettingsWrapper(
            context,
            binding.customBackgroundLayout
        ) {
            // Android can restore the pager fragment with its no-arg constructor.
            val settingsPage = parentFragment?.takeIf { it.isAdded }
                ?: requireActivity().supportFragmentManager.findFragmentById(R.id.container_fragment) as? FragmentWithAnim
            settingsPage?.apply {
                ZHTools.swapFragmentWithAnim(
                    this,
                    CustomBackgroundFragment::class.java,
                    CustomBackgroundFragment.TAG,
                    null
                )
            }
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.animation,
            binding.animationLayout,
            binding.animation
        )

        SeekBarSettingsWrapper(
            context,
            AllSettings.animationSpeed,
            binding.animationSpeedLayout,
            binding.animationSpeedTitle,
            binding.animationSpeedSummary,
            binding.animationSpeedValue,
            binding.animationSpeed,
            "ms"
        )

        SeekBarSettingsWrapper(
            context,
            AllSettings.pageOpacity,
            binding.pageOpacityLayout,
            binding.pageOpacityTitle,
            binding.pageOpacitySummary,
            binding.pageOpacityValue,
            binding.pageOpacity,
            "%"
        ).setOnSeekBarProgressChangeListener {
            EventBus.getDefault().post(PageOpacityChangeEvent(it))
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.enableLogOutput,
            binding.enableLogOutputLayout,
            binding.enableLogOutput
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.quitLauncher,
            binding.quitLauncherLayout,
            binding.quitLauncher
        )

        BaseSettingsWrapper(
            context,
            binding.cleanUpCacheLayout
        ) {
            start(context)
        }

        BaseSettingsWrapper(
            context,
            binding.checkUpdateLayout
        ) {
            UpdateUtils.checkDownloadedPackage(context, force = true, ignore = false)
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.acceptPreReleaseUpdates,
            binding.acceptPreReleaseUpdatesLayout,
            binding.acceptPreReleaseUpdates
        )

        val notificationPermissionRequest = SwitchSettingsWrapper(
            context,
            AllSettings.notificationPermissionRequest,
            binding.notificationPermissionRequestLayout,
            binding.notificationPermissionRequest
        )
        setupNotificationRequestPreference(notificationPermissionRequest)
    }

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, Animations.BounceInDown))
    }

    private fun setupNotificationRequestPreference(notificationPermissionRequest: SwitchSettingsWrapper) {
        val activity = requireActivity()
        if (activity is LauncherActivity) {
            if (ZHTools.checkForNotificationPermission()) notificationPermissionRequest.setGone()
            notificationPermissionRequest.switchView.setOnCheckedChangeListener { _, _ ->
                activity.askForNotificationPermission {
                    notificationPermissionRequest.mainView.visibility = View.GONE
                }
            }
        } else {
            notificationPermissionRequest.mainView.visibility = View.GONE
        }
    }
}