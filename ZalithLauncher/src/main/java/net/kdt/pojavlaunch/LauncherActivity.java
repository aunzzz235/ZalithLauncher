package net.kdt.pojavlaunch;

import static com.movtery.zalithlauncher.launch.LaunchGame.preLaunch;
import static net.kdt.pojavlaunch.Tools.currentDisplayMetrics;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.kdt.mcgui.ProgressLayout;
import com.movtery.anim.AnimPlayer;
import com.movtery.anim.animations.Animations;
import com.movtery.zalithlauncher.InfoDistributor;
import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.context.ContextExecutor;
import com.movtery.zalithlauncher.databinding.ActivityLauncherBinding;
import com.movtery.zalithlauncher.event.single.LaunchGameEvent;
import com.movtery.zalithlauncher.event.single.MainBackgroundChangeEvent;
import com.movtery.zalithlauncher.event.single.PageOpacityChangeEvent;
import com.movtery.zalithlauncher.event.single.SwapToLoginEvent;
import com.movtery.zalithlauncher.event.sticky.MinecraftVersionValueEvent;
import com.movtery.zalithlauncher.event.value.AddFragmentEvent;
import com.movtery.zalithlauncher.event.value.DownloadProgressKeyEvent;
import com.movtery.zalithlauncher.event.value.InstallGameEvent;
import com.movtery.zalithlauncher.event.value.InstallLocalModpackEvent;
import com.movtery.zalithlauncher.event.value.LocalLoginEvent;
import com.movtery.zalithlauncher.event.value.MicrosoftLoginEvent;
import com.movtery.zalithlauncher.event.value.OtherLoginEvent;
import com.movtery.zalithlauncher.feature.accounts.AccountType;
import com.movtery.zalithlauncher.feature.accounts.AccountsManager;
import com.movtery.zalithlauncher.feature.accounts.LocalAccountUtils;
import com.movtery.zalithlauncher.feature.background.BackgroundManager;
import com.movtery.zalithlauncher.feature.background.BackgroundType;
import com.movtery.zalithlauncher.feature.download.item.ModLoaderWrapper;
import com.movtery.zalithlauncher.feature.log.Logging;
import com.movtery.zalithlauncher.feature.mod.modpack.install.InstallExtra;
import com.movtery.zalithlauncher.feature.mod.modpack.install.LocalPackArchive;
import com.movtery.zalithlauncher.feature.mod.modpack.install.InstallLocalModPack;
import com.movtery.zalithlauncher.feature.mod.modpack.install.ModPackInfo;
import com.movtery.zalithlauncher.feature.mod.modpack.install.ModPackUtils;
import com.movtery.zalithlauncher.feature.notice.CheckNewNotice;
import com.movtery.zalithlauncher.feature.notice.NoticeInfo;
import com.movtery.zalithlauncher.feature.update.UpdateUtils;
import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.VersionsManager;
import com.movtery.zalithlauncher.feature.version.install.GameInstaller;
import com.movtery.zalithlauncher.feature.version.install.InstallTask;
import com.movtery.zalithlauncher.plugins.renderer.RendererPlugin;
import com.movtery.zalithlauncher.plugins.renderer.RendererPluginManager;
import com.movtery.zalithlauncher.setting.AllSettings;
import com.movtery.zalithlauncher.task.Task;
import com.movtery.zalithlauncher.task.TaskExecutors;
import com.movtery.zalithlauncher.ui.activity.BaseActivity;
import com.movtery.zalithlauncher.ui.activity.ErrorActivity;
import com.movtery.zalithlauncher.ui.dialog.EditTextDialog;
import com.movtery.zalithlauncher.ui.dialog.TipDialog;
import com.movtery.zalithlauncher.ui.fragment.AccountFragment;
import com.movtery.zalithlauncher.ui.fragment.BaseFragment;
import com.movtery.zalithlauncher.ui.fragment.DownloadFragment;
import com.movtery.zalithlauncher.ui.fragment.DownloadModFragment;
import com.movtery.zalithlauncher.ui.fragment.SettingsFragment;
import com.movtery.zalithlauncher.ui.subassembly.settingsbutton.ButtonType;
import com.movtery.zalithlauncher.ui.subassembly.settingsbutton.SettingsButtonWrapper;
import com.movtery.zalithlauncher.ui.subassembly.view.DraggableViewWrapper;
import com.movtery.zalithlauncher.utils.StoragePermissionsUtils;
import com.movtery.zalithlauncher.utils.ZHTools;
import com.movtery.zalithlauncher.utils.anim.ViewAnimUtils;
import com.movtery.zalithlauncher.utils.file.FileTools;
import com.movtery.zalithlauncher.ui.WallpaperColorPolicy;
import com.movtery.zalithlauncher.ui.WallpaperGlassBackdrop;
import com.movtery.zalithlauncher.ui.FrostedPanelDrawable;
import com.movtery.zalithlauncher.ui.GlassStylePolicy;
import com.movtery.zalithlauncher.utils.stringutils.ShiftDirection;
import com.movtery.zalithlauncher.utils.stringutils.StringUtils;

import net.kdt.pojavlaunch.authenticator.microsoft.MicrosoftBackgroundLogin;
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension;
import net.kdt.pojavlaunch.fragments.MainMenuFragment;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.progresskeeper.TaskCountListener;
import net.kdt.pojavlaunch.services.ProgressServiceKeeper;
import net.kdt.pojavlaunch.tasks.AsyncVersionList;
import net.kdt.pojavlaunch.utils.NotificationUtils;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;
import java.util.concurrent.Future;

public class LauncherActivity extends BaseActivity {
    private final AnimPlayer noticeAnimPlayer = new AnimPlayer();
    public final ActivityResultLauncher<Object> modInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (uris) -> {
                if (uris != null) {
                    Tools.launchModInstaller(this, uris.get(0));
                }
            });

    private ActivityLauncherBinding binding;
    private SettingsButtonWrapper mSettingsButtonWrapper;
    private ProgressServiceKeeper mProgressServiceKeeper;
    private NotificationManager mNotificationManager;
    private Future<?> checkNotice;

    /* Allows to switch from one button "type" to another */
    private final FragmentManager.FragmentLifecycleCallbacks mFragmentCallbackListener = new FragmentManager.FragmentLifecycleCallbacks() {
        @Override
        public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
            if (binding != null && f == getCurrentFragment()) updateZ3PageStyle(f);
            if (binding != null && f.getView() != null && !(getCurrentFragment() instanceof net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment)) styleZ3Panels(f.getView(), z3PanelOpacity);
            if (mSettingsButtonWrapper == null) return;
            mSettingsButtonWrapper.setButtonType(ButtonType.SETTINGS);
        }
    };

    private final TaskCountListener mDoubleLaunchPreventionListener = taskCount -> {
        // Hide the notification that starts the game if there are tasks executing.
        // Prevents the user from trying to launch the game with tasks ongoing.
        if (taskCount > 0) {
            TaskExecutors.runInUIThread(() -> mNotificationManager.cancel(NotificationUtils.NOTIFICATION_ID_GAME_START));
        }
    };

    private ActivityResultLauncher<String[]> z3ImportPicker;
    private ActivityResultLauncher<String> z3ExportPicker;
    private ActivityResultLauncher<String[]> z3ResourcePicker;
    private String z3ImportPart;
    private Version z3ExportVersion;
    private String[] z3ExportParts, z3ExportMods;
    private boolean z3ExportMrpack, z3PackBusy;
    private WallpaperColorPolicy.Theme z3Colors = WallpaperColorPolicy.fixed(0xFF65B8FF);
    private int z3Accent = z3Colors.accent;
    private int z3PanelColor = z3Colors.panel;
    private WeakReference<android.graphics.drawable.Drawable> z3SampledWallpaper = new WeakReference<>(null);
    private WallpaperColorPolicy.Theme z3WallpaperColors = z3Colors;
    private final java.util.WeakHashMap<View, Integer> z3ListAccent = new java.util.WeakHashMap<>();
    private final java.util.WeakHashMap<View, Integer> z3NavAccent = new java.util.WeakHashMap<>();
    private final java.util.WeakHashMap<View, Integer> z3ControlAccent = new java.util.WeakHashMap<>();
    private final java.util.WeakHashMap<android.graphics.drawable.Drawable, Integer> z3RippleAccent = new java.util.WeakHashMap<>();
    private final java.util.WeakHashMap<android.graphics.drawable.Drawable, Integer> z3TonalShapes = new java.util.WeakHashMap<>();
    private int z3PanelOpacity = com.movtery.zalithlauncher.ui.UiOpacityPolicy.alpha(com.movtery.zalithlauncher.ui.UiOpacityPolicy.DEFAULT_PERCENT);
    private final java.util.WeakHashMap<android.widget.TextView, Integer> z3TextRoles = new java.util.WeakHashMap<>();
    private WallpaperGlassBackdrop z3GlassBackdrop;
    private int z3HeaderAccent = 0xFF65B8FF;
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener z3PanelLayoutListener = () -> {
        if (binding != null && !(getCurrentFragment() instanceof net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment)) {
            if (z3GlassBackdrop != null) z3GlassBackdrop.refresh();
            styleZ3Panels(binding.containerFragment, z3PanelOpacity);
            styleZ3Panels(findViewById(R.id.z3_nav), z3PanelOpacity);
            styleZ3Panels(findViewById(R.id.z3_toggle_sidebar), z3PanelOpacity);
        }
    };
    private ActivityResultLauncher<String> mRequestNotificationPermissionLauncher;
    private WeakReference<Runnable> mRequestNotificationPermissionRunnable;

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(PageOpacityChangeEvent event) {
        setPageOpacity(event.getProgress());
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(MainBackgroundChangeEvent event) {
        refreshBackground();
        setPageOpacity(AllSettings.getPageOpacity().getValue());
    }

    @Subscribe()
    public void event(SwapToLoginEvent event) {
        Fragment currentFragment = getCurrentFragment();
        //如果当前可见的Fragment不为空，则判断当前的Fragment是否为AccountFragment，不是就跳转至AccountFragment
        if (currentFragment == null || getVisibleFragment(AccountFragment.TAG) != null) return;
        ZHTools.swapFragmentWithAnim(currentFragment, AccountFragment.class, AccountFragment.TAG, null);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(LaunchGameEvent event) {
        if (z3PackBusy || binding.progressLayout.hasProcesses()) {
            Toast.makeText(this, R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return;
        }

        Version version = VersionsManager.INSTANCE.getCurrentVersion();
        if (version == null) {
            Toast.makeText(this, R.string.error_no_version, Toast.LENGTH_LONG).show();
            return;
        }

        if (AccountsManager.INSTANCE.getAllAccounts().isEmpty()) {
            Toast.makeText(this, R.string.account_no_saved_accounts, Toast.LENGTH_LONG).show();
            EventBus.getDefault().post(new SwapToLoginEvent());
            return;
        }

        RendererPlugin rendererPlugin = RendererPluginManager.getConfigurablePluginOrNull(version.getRenderer());
        if (rendererPlugin != null) {
            StoragePermissionsUtils.checkPermissions(
                    this,
                    R.string.generic_warning,
                    getString(R.string.permissions_storage_for_renderer_config, rendererPlugin.getDisplayName(), InfoDistributor.APP_NAME),
                    new StoragePermissionsUtils.PermissionGranted() {
                        @Override
                        public void granted() {
                            launchGame(version);
                        }

                        @Override
                        public void cancelled() {
                            launchGame(version);
                        }
                    }
            );
            return;
        }

        launchGame(version);
    }

    @Subscribe()
    public void event(MicrosoftLoginEvent event) {
        new MicrosoftBackgroundLogin(false, event.getUri().getQueryParameter("code")).performLogin(
                this, null,
                AccountsManager.INSTANCE.getDoneListener(),
                AccountsManager.INSTANCE.getErrorListener()
        );
    }

    @Subscribe()
    public void event(OtherLoginEvent event) {
        Task.runTask(() -> {
                    event.getAccount().save();
                    Logging.i("Account", "Saved the account : " + event.getAccount().username);
                    return null;
                }).onThrowable(e -> {
                    Logging.e("Account", "Failed to save the account");
                    runOnUiThread(() -> Toast.makeText(this, "Account authenticated, but secure storage failed. Please try again.", Toast.LENGTH_LONG).show());
                })
                .ended(TaskExecutors.getAndroidUI(), ignored -> AccountsManager.INSTANCE.getDoneListener().onLoginDone(event.getAccount()))
                .execute();
    }

    @Subscribe()
    public void event(LocalLoginEvent event) {
        String userName = event.getUserName();
        MinecraftAccount localAccount = new MinecraftAccount();
        localAccount.username = userName;
        localAccount.accountType = AccountType.LOCAL.getType();
        try {
            localAccount.save();
            Logging.i("Account", "Saved the account : " + localAccount.username);
        } catch (IOException e) {
            Logging.e("Account", "Failed to save the account");
            Toast.makeText(this, "Could not save account. Please try again.", Toast.LENGTH_LONG).show();
            return;
        }

        AccountsManager.INSTANCE.getDoneListener().onLoginDone(localAccount);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(InstallLocalModpackEvent event) {
        InstallExtra installExtra = event.getInstallExtra();
        if (!installExtra.startInstall) return;

        if (binding.progressLayout.hasProcesses()) {
            Toast.makeText(this, R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return;
        }

        File dirGameModpackFile = new File(installExtra.modpackPath);
        ModPackInfo info = ModPackUtils.determineModpack(dirGameModpackFile);
        if (info.getType() == ModPackUtils.ModPackEnum.CURSEFORGE) {
            Toast.makeText(this, "CurseForge manifest packs are disabled. Import a Modrinth .mrpack or supported local ZIP instead.", Toast.LENGTH_LONG).show();
            return;
        }
        if (info.getType() == ModPackUtils.ModPackEnum.UNKNOWN) {
            InstallLocalModPack.showUnSupportDialog(this);
            return;
        }

        String modPackName = info.getName() != null ? info.getName() : FileTools.getFileNameWithoutExtension(dirGameModpackFile);

        new EditTextDialog.Builder(this)
                .setTitle(R.string.version_install_new)
                .setEditText(modPackName)
                .setAsRequired()
                .setConfirmListener((editText, checked) -> {
                    String customName = editText.getText().toString();

                    if (FileTools.isFilenameInvalid(editText)) {
                        return false;
                    }

                    if (VersionsManager.INSTANCE.isVersionExists(customName, true)) {
                        editText.setError(getString(R.string.version_install_exists));
                        return false;
                    }

                    Task.runTask(() -> {
                        ModLoaderWrapper modLoaderWrapper = InstallLocalModPack.installModPack(this, info.getType(), dirGameModpackFile, customName);
                        if (modLoaderWrapper != null) {
                            InstallTask downloadTask = modLoaderWrapper.getDownloadTask();

                            if (downloadTask != null) {
                                runOnUiThread(() -> Toast.makeText(this, getString(R.string.modpack_prepare_mod_loader_installation), Toast.LENGTH_SHORT).show());

                                Logging.i("Install Version", "Installing ModLoader: " + modLoaderWrapper.getModLoaderVersion());
                                File file = downloadTask.run(customName);
                                if (file != null) {
                                    return new kotlin.Pair<>(modLoaderWrapper, file);
                                }
                            }
                        }
                        return null;
                    }).beforeStart(TaskExecutors.getAndroidUI(), () -> ProgressLayout.setProgress(ProgressLayout.INSTALL_RESOURCE, 0, R.string.generic_waiting)).ended(filePair -> {
                        if (filePair != null) {
                            try {
                                ModPackUtils.startModLoaderInstall(filePair.getFirst(), LauncherActivity.this, filePair.getSecond(), customName);
                            } catch (Throwable e) {
                                throw new RuntimeException(e);
                            }
                        }
                    }).onThrowable(TaskExecutors.getAndroidUI(), e -> Tools.showErrorRemote(this, R.string.modpack_install_download_failed, e))
                    .finallyTask(TaskExecutors.getAndroidUI(), () -> ProgressLayout.clearProgress(ProgressLayout.INSTALL_RESOURCE))
                    .execute();

                    return true;
                }).showDialog();
    }

    @Subscribe()
    public void event(InstallGameEvent event) {
        new GameInstaller(this, event).installGame();
    }

    @Subscribe()
    public void event(DownloadProgressKeyEvent event) {
        if (event.getObserve()) {
            binding.progressLayout.observe(event.getProgressKey());
        } else {
            binding.progressLayout.unObserve(event.getProgressKey());
        }
    }

    @Subscribe()
    public synchronized void event(AddFragmentEvent event) {
        Fragment currentFragment = getCurrentFragment();
        if (currentFragment != null) {
            try {
                AddFragmentEvent.FragmentActivityCallBack activityCallBack = event.getFragmentActivityCallback();
                if (activityCallBack != null) {
                    activityCallBack.callBack(currentFragment.requireActivity());
                }
                ZHTools.addFragment(
                        currentFragment,
                        event.getFragmentClass(),
                        event.getFragmentTag(),
                        event.getBundle()
                );
            } catch (Exception e) {
                Logging.e("LauncherActivity", "Failed attempt to jump to a new Fragment!", e);
            }
        }
    }

    public void applyZ3Orientation() {
        int choice = getSharedPreferences("z3_ui", MODE_PRIVATE).getInt("orientation", 1);
        int requested = binding != null && getCurrentFragment() instanceof net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : choice == 1 ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : choice == 2 ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        if (getRequestedOrientation() != requested) setRequestedOrientation(requested);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        android.content.SharedPreferences z3 = getSharedPreferences("z3_ui", MODE_PRIVATE);
        if (!z3.getBoolean("landscape_v5_initialized", false)) {
            z3.edit().putInt("orientation", 1).putBoolean("landscape_v5_initialized", true).apply();
        }
        if (!z3.getBoolean("z3_clean_v29_initialized", false)) {
            // Never overwrite a wallpaper/opacity setting selected before an update.
            android.content.SharedPreferences.Editor editor = z3.edit();
            if (!z3.contains("wallpaper_fit")) editor.putInt("wallpaper_fit", 0);
            if (!z3.contains("wallpaper_brightness")) editor.putInt("wallpaper_brightness", 100);
            if (!z3.contains("color_mode")) editor.putInt("color_mode", 1);
            editor.putBoolean("z3_clean_v29_initialized", true).apply();
        }
        if (!z3.getBoolean("z3_glass_v30_initialized", false)) {
            z3.edit().putBoolean("z3_glass_v30_initialized", true).apply();
        }
        // One-time migration of the old default; never force subsequent user changes.
        if (!z3.getBoolean("z3_opacity_80_initialized", false)) {
            int old = AllSettings.getPageOpacity().getValue();
            int migrated = com.movtery.zalithlauncher.ui.UiOpacityPolicy.migratedPercent(old);
            if (old != migrated) AllSettings.getPageOpacity().put(migrated).save();
            z3.edit().putBoolean("z3_opacity_80_initialized", true).apply();
        }
        applyZ3Orientation();
        binding = ActivityLauncherBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        z3GlassBackdrop = new WallpaperGlassBackdrop(binding.backgroundView);

        z3ImportPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null || !beginPackWork("Reading ZIP / modpack")) return;
            new Thread(() -> {
                File pack = null;
                try {
                    pack = Z3PackFiles.copyImport(this, uri);
                    File archive = pack;
                    ModPackInfo info = ModPackUtils.determineModpack(archive);
                    if (info.getType() == ModPackUtils.ModPackEnum.CURSEFORGE) {
                        archive.delete();
                        runOnUiThread(() -> { endPackWork(); packMessage("CurseForge manifest imports remain disabled."); });
                    } else if (info.getType() != ModPackUtils.ModPackEnum.UNKNOWN) {
                        runOnUiThread(() -> {
                            endPackWork();
                            if (!isFinishing() && !isDestroyed()) event(new InstallLocalModpackEvent(new InstallExtra(true, archive.getAbsolutePath())));
                            else archive.delete();
                        });
                    } else {
                        java.util.Map<String,Integer> contents = LocalPackArchive.inspect(archive);
                        runOnUiThread(() -> {
                            endPackWork();
                            if (!isFinishing() && !isDestroyed()) choosePackVersion(true, target -> showRawImport(archive, contents, target), () -> archive.delete());
                            else archive.delete();
                        });
                    }
                } catch (Exception ex) {
                    if (pack != null) pack.delete();
                    runOnUiThread(() -> { endPackWork(); packMessage("Import: " + ex.getMessage()); });
                }
            }, "Z3 inspect pack").start();
        });
        z3ResourcePicker = registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
            String part = z3ImportPart;
            z3ImportPart = null;
            if (part == null || uris == null || uris.isEmpty()) return;
            choosePackVersion(true, target -> {
                if (!beginPackWork("Importing " + part)) return;
                new Thread(() -> {
                    try {
                        int[] count = Z3PackFiles.copyResources(this, uris, target.getGameDir(), part);
                        runOnUiThread(() -> { endPackWork(); packMessage("Imported " + count[0] + " files, skipped " + count[1] + " existing."); });
                    } catch (Exception ex) {
                        runOnUiThread(() -> { endPackWork(); packMessage("Import: " + ex.getMessage()); });
                    }
                }, "Z3 import files").start();
            }, () -> {});
        });
        z3ExportPicker = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), uri -> {
            Version version = z3ExportVersion;
            String[] parts = z3ExportParts, mods = z3ExportMods;
            boolean mrpack = z3ExportMrpack;
            z3ExportVersion = null;
            z3ExportParts = null;
            z3ExportMods = null;
            if (uri == null || version == null || parts == null || !beginPackWork("Exporting ZIP / modpack")) return;
            new Thread(() -> {
                try {
                    int count = Z3PackFiles.exportPack(this, uri, version, parts, mrpack, mods);
                    runOnUiThread(() -> { endPackWork(); packMessage("Exported " + count + " files."); });
                } catch (Exception ex) {
                    runOnUiThread(() -> { endPackWork(); packMessage("Export: " + ex.getMessage()); });
                }
            }, "Z3 export").start();
        });
        if (savedInstanceState != null) {
            z3ImportPart = savedInstanceState.getString("z3_import_part");
            z3ExportVersion = savedInstanceState.getParcelable("z3_export_version");
            z3ExportParts = savedInstanceState.getStringArray("z3_export_parts");
            z3ExportMods = savedInstanceState.getStringArray("z3_export_mods");
            z3ExportMrpack = savedInstanceState.getBoolean("z3_export_mrpack");
        }
        processFragment();
        processViews();
        binding.containerFragment.getViewTreeObserver().addOnGlobalLayoutListener(z3PanelLayoutListener);

        mRequestNotificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isAllowed -> {
                    if(!isAllowed) handleNoNotificationPermission();
                    else {
                        Runnable runnable = Tools.getWeakReference(mRequestNotificationPermissionRunnable);
                        if(runnable != null) runnable.run();
                    }
                }
        );
        checkNotificationPermission();

        mNotificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        ProgressKeeper.addTaskCountListener(mDoubleLaunchPreventionListener);
        ProgressKeeper.addTaskCountListener((mProgressServiceKeeper = new ProgressServiceKeeper(this)));
        ProgressKeeper.addTaskCountListener(binding.progressLayout);

        new AsyncVersionList().getVersionList(versions -> EventBus.getDefault().postSticky(
                        new MinecraftVersionValueEvent(versions)),
                false
        );

        checkNotice();

        //检查已经下载后的包，或者检查更新
        Task.runTask(() -> {
            UpdateUtils.checkDownloadedPackage(this, false, true);
            return null;
        }).execute();
    }

    private void processFragment() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Fragment currentFragment = getCurrentFragment();
                if (currentFragment instanceof BaseFragment && !((BaseFragment) currentFragment).onBackPressed()) {
                    //Fragment那边拒绝了返回事件
                    return;
                }

                //如果栈中只剩下1个或没有Fragment，则直接退出启动器
                if (getSupportFragmentManager().getBackStackEntryCount() <= 1) {
                    finish();
                } else {
                    getSupportFragmentManager().popBackStackImmediate();
                }
            }
        });

        FragmentManager fragmentManager = getSupportFragmentManager();
        //如果栈中没有Fragment，那么就将主Fragment添加进来
        if (fragmentManager.getBackStackEntryCount() < 1) {
            fragmentManager.beginTransaction()
                    .setReorderingAllowed(true)
                    .addToBackStack(MainMenuFragment.TAG)
                    .add(R.id.container_fragment, MainMenuFragment.class, null, MainMenuFragment.TAG).commit();
        }
    }

    public void openZ3Page(Class<? extends Fragment> page, String tag, Bundle args) {
        Fragment current = getCurrentFragment();
        if (current == null || getSupportFragmentManager().isStateSaved()) return;
        if (page.isInstance(current) && args == null) return;
        ZHTools.swapFragmentWithAnim(current, page, tag, args);
    }

    private void packMessage(String message) {
        if (!isFinishing() && !isDestroyed()) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private boolean beginPackWork(String label) {
        if (z3PackBusy || ProgressKeeper.getTaskCount() != 0) { packMessage(getString(R.string.tasks_ongoing)); return false; }
        z3PackBusy = true;
        ProgressLayout.setProgress(ProgressLayout.INSTALL_RESOURCE, 0, R.string.z3_pack_status, label);
        return true;
    }

    private void endPackWork() {
        z3PackBusy = false;
        ProgressLayout.clearProgress(ProgressLayout.INSTALL_RESOURCE);
    }

    private void choosePackVersion(boolean isolated, java.util.function.Consumer<Version> action, Runnable cancelled) {
        java.util.List<Version> versions = new java.util.ArrayList<>();
        for (Version v : VersionsManager.INSTANCE.getVersions())
            if (v.isValid() && (!isolated || v.isIsolation())) versions.add(v);
        if (versions.isEmpty()) {
            packMessage(isolated ? "Install a version and enable Version Isolation before importing files." : "Install a game version first.");
            cancelled.run(); return;
        }
        Version current = VersionsManager.INSTANCE.getCurrentVersion();
        String[] names = new String[versions.size()];
        int[] selected = {0};
        for (int i=0; i<versions.size(); i++) {
            Version v = versions.get(i);
            names[i] = v.getVersionName() + (v.isIsolation() ? "" : " (shared game folder)");
            if (current != null && v.getVersionPath().equals(current.getVersionPath())) selected[0] = i;
        }
        boolean[] confirmed = {false};
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(isolated ? "Select isolated destination version" : "Select source version")
            .setSingleChoiceItems(names, selected[0], (d, i) -> selected[0] = i)
            .setPositiveButton("Continue", (d, w) -> { confirmed[0] = true; action.accept(versions.get(selected[0])); })
            .setNegativeButton(android.R.string.cancel, null).create();
        dialog.setOnDismissListener(d -> { if (!confirmed[0]) cancelled.run(); });
        dialog.show();
    }

    public void importZ3Pack() {
        if (z3PackBusy || ProgressKeeper.getTaskCount() != 0) { packMessage(getString(R.string.tasks_ongoing)); return; }
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Import")
            .setItems(new String[]{"Modpack / local ZIP (.zip, .mrpack)", "Mods (.jar)", "Resource packs (.zip)", "Shader packs (.zip)"}, (d, which) -> {
                if (which == 0) z3ImportPicker.launch(new String[]{"*/*"});
                else {
                    z3ImportPart = new String[]{"mods", "resourcepacks", "shaderpacks"}[which-1];
                    z3ResourcePicker.launch(new String[]{"*/*"});
                }
            }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void showRawImport(File archive, java.util.Map<String,Integer> contents, Version target) {
        String[] parts = contents.keySet().toArray(new String[0]);
        String[] labels = new String[parts.length];
        boolean[] selected = new boolean[parts.length];
        for (int i=0; i<parts.length; i++) {
            labels[i] = parts[i] + " (" + contents.get(parts[i]) + " files)";
            selected[i] = !parts[i].equals("options.txt") && !parts[i].equals("servers.dat");
        }
        boolean[] confirmed = {false};
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Import ZIP → " + target.getVersionName())
            .setMultiChoiceItems(labels, selected, (d, i, checked) -> selected[i] = checked)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Import · skip existing", (d, w) -> {
                java.util.List<String> chosen = new java.util.ArrayList<>();
                for (int i=0; i<parts.length; i++) if (selected[i]) chosen.add(parts[i]);
                if (chosen.isEmpty() || !target.isValid() || !target.isIsolation() || !beginPackWork("Importing into " + target.getVersionName())) {
                    packMessage("No content selected or destination unavailable."); return;
                }
                confirmed[0] = true;
                new Thread(() -> {
                    try {
                        LocalPackArchive.Result result = LocalPackArchive.importInto(archive, target.getGameDir(), chosen);
                        runOnUiThread(() -> { endPackWork(); packMessage("Imported " + result.imported + " files, skipped " + result.skipped + " existing."); });
                    } catch (Exception ex) {
                        runOnUiThread(() -> { endPackWork(); packMessage("Import: " + ex.getMessage()); });
                    } finally { archive.delete(); }
                }, "Z3 import ZIP").start();
            }).create();
        dialog.setOnDismissListener(d -> { if (!confirmed[0]) archive.delete(); });
        dialog.show();
    }

    public void exportZ3Pack() {
        if (z3PackBusy || ProgressKeeper.getTaskCount() != 0) { packMessage(getString(R.string.tasks_ongoing)); return; }
        choosePackVersion(false, target -> new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Export · " + target.getVersionName())
            .setItems(new String[]{"Local ZIP (mods, resources, configs, etc.)", "Modrinth modpack (.mrpack)", "Selected mods only (.zip)"}, (d, which) -> {
                if (which == 2) chooseModsToExport(target);
                else choosePackParts(target, which == 1);
            }).setNegativeButton(android.R.string.cancel, null).show(), () -> {});
    }

    private void choosePackParts(Version target, boolean mrpack) {
        if (mrpack && target.getVersionInfo() == null) { packMessage("Version metadata is required for .mrpack; use local ZIP."); return; }
        String[] parts = LocalPackArchive.PARTS.toArray(new String[0]);
        boolean[] chosen = new boolean[parts.length];
        for (int i=0; i<parts.length; i++) chosen[i] = java.util.Arrays.asList("mods","resourcepacks","shaderpacks","config","defaultconfigs").contains(parts[i]);
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle((mrpack ? "Modrinth .mrpack" : "Local ZIP") + " · " + target.getVersionName())
            .setMultiChoiceItems(parts, chosen, (d, i, checked) -> chosen[i] = checked)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Export", (d, w) -> {
                java.util.List<String> selected = new java.util.ArrayList<>();
                for (int i=0; i<parts.length; i++) if (chosen[i]) selected.add(parts[i]);
                if (selected.isEmpty()) { packMessage("Choose at least one folder."); return; }
                launchPackExport(target, selected.toArray(new String[0]), mrpack, null);
            }).show();
    }

    private void chooseModsToExport(Version target) {
        File[] mods = new File(target.getGameDir(), "mods").listFiles(file ->
            file.isFile() && file.getName().toLowerCase(java.util.Locale.ROOT).matches(".*\\.jar(\\.disabled)?$"));
        if (mods == null || mods.length == 0) { packMessage("No mods found in this version."); return; }
        java.util.Arrays.sort(mods, java.util.Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        String[] names = new String[mods.length];
        boolean[] selected = new boolean[mods.length];
        for (int i=0; i<mods.length; i++) { names[i] = mods[i].getName(); selected[i] = true; }
        new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Select mods")
            .setMultiChoiceItems(names, selected, (d,i,checked) -> selected[i] = checked)
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Export ZIP", (d,w) -> {
                java.util.List<String> files = new java.util.ArrayList<>();
                for (int i=0; i<names.length; i++) if (selected[i]) files.add(names[i]);
                if (files.isEmpty()) { packMessage("Select at least one mod."); return; }
                launchPackExport(target, new String[]{"mods"}, false, files.toArray(new String[0]));
            }).show();
    }

    private void launchPackExport(Version target, String[] parts, boolean mrpack, String[] mods) {
        z3ExportVersion = target;
        z3ExportParts = parts;
        z3ExportMrpack = mrpack;
        z3ExportMods = mods;
        z3ExportPicker.launch(target.getVersionName() + (mods != null ? "-mods" : "-pack") + (mrpack ? ".mrpack" : ".zip"));
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString("z3_import_part", z3ImportPart);
        outState.putParcelable("z3_export_version", z3ExportVersion);
        outState.putStringArray("z3_export_parts", z3ExportParts);
        outState.putStringArray("z3_export_mods", z3ExportMods);
        outState.putBoolean("z3_export_mrpack", z3ExportMrpack);
        super.onSaveInstanceState(outState);
    }

    public void repairZ3Version() {
        Version version = VersionsManager.INSTANCE.getCurrentVersion();
        if (version == null || ProgressKeeper.getTaskCount() != 0) {
            Toast.makeText(this, "Select a version and finish active tasks first", Toast.LENGTH_LONG).show(); return;
        }
        String name = version.getVersionName();
        JMinecraftVersionList.Version official = net.kdt.pojavlaunch.tasks.AsyncMinecraftDownloader.getListedVersion(name);
        if (official == null && !new File(version.getVersionPath(), name + ".json").isFile()) {
            Toast.makeText(this, "Version manifest missing; reinstall the loader to restore it.", Toast.LENGTH_LONG).show(); return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Repair game files")
            .setMessage("Check and download missing Minecraft files using the existing downloader. Mods and worlds are not deleted. Enable library and manifest verification in Launcher settings to check hashes.")
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Repair", (dialog, which) -> {
                new net.kdt.pojavlaunch.tasks.MinecraftDownloader().start(official, name,
                    new net.kdt.pojavlaunch.tasks.AsyncMinecraftDownloader.DoneListener() {
                        @Override public void onDownloadDone() { runOnUiThread(() -> Toast.makeText(LauncherActivity.this, "Game file check complete", Toast.LENGTH_LONG).show()); }
                        @Override public void onDownloadFailed(Throwable error) { runOnUiThread(() -> Toast.makeText(LauncherActivity.this, "Repair: " + error.getMessage(), Toast.LENGTH_LONG).show()); }
                    });
            }).show();
    }

    public void openZ3ThemeOptions() {
        android.content.SharedPreferences prefs = getSharedPreferences("z3_ui", MODE_PRIVATE);
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("UI Color")
            .setSingleChoiceItems(new String[]{"Z3 Blue (fixed)", "Auto (follow wallpaper)", "Purple", "Green", "Rose"}, prefs.getInt("color_mode", 1), (dialog, which) -> {
                prefs.edit().putInt("color_mode", which).apply();
                refreshTopBarColor();
                dialog.dismiss();
            }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Quick access from a long-press on the Settings gear. Cancel restores original opacity. */
    public void openZ3OpacityOptions() {
        final int previous = AllSettings.getPageOpacity().getValue();
        final int standard = com.movtery.zalithlauncher.ui.UiOpacityPolicy.DEFAULT_PERCENT;
        android.widget.LinearLayout panel = new android.widget.LinearLayout(this);
        panel.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = Math.round(20 * getResources().getDisplayMetrics().density);
        panel.setPadding(padding, padding / 2, padding, padding / 2);
        android.widget.TextView value = new android.widget.TextView(this);
        value.setGravity(android.view.Gravity.CENTER);
        value.setTextSize(18);
        value.setText(previous + "%");
        android.widget.SeekBar slider = new android.widget.SeekBar(this);
        slider.setMax(100);
        slider.setProgress(previous);
        slider.setProgressTintList(ColorStateList.valueOf(z3Accent));
        slider.setThumbTintList(ColorStateList.valueOf(z3Accent));
        slider.setContentDescription(getString(R.string.z3_ui_opacity));
        panel.addView(value);
        panel.addView(slider, new android.widget.LinearLayout.LayoutParams(-1, Math.round(48 * getResources().getDisplayMetrics().density)));
        android.widget.TextView hint = new android.widget.TextView(this);
        hint.setText(R.string.z3_ui_opacity_desc);
        panel.addView(hint);
        slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean user) {
                value.setText(progress + "%");
                setPageOpacity(progress);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.z3_ui_opacity).setView(panel)
            .setPositiveButton(android.R.string.ok, (d, w) -> AllSettings.getPageOpacity().put(slider.getProgress()).save())
            .setNeutralButton(R.string.z3_ui_opacity_reset, (d, w) -> AllSettings.getPageOpacity().put(standard).save())
            .setNegativeButton(android.R.string.cancel, null).create();
        dialog.setOnDismissListener(d -> {
            int saved = AllSettings.getPageOpacity().getValue();
            setPageOpacity(saved);
            android.widget.SeekBar settingsSlider = findViewById(R.id.pageOpacity);
            if (settingsSlider != null && settingsSlider.getProgress() != saved) settingsSlider.setProgress(saved);
        });
        dialog.show();
    }

    private void installZ3Navigation() {
        android.content.SharedPreferences prefs = getSharedPreferences("z3_ui", MODE_PRIVATE);
        View rail = findViewById(R.id.z3_nav);
        rail.setVisibility(prefs.getBoolean("sidebar_visible", false) ? View.VISIBLE : View.GONE);
        findViewById(R.id.z3_toggle_sidebar).setOnClickListener(v -> {
            boolean show = rail.getVisibility() != View.VISIBLE;
            rail.setVisibility(show ? View.VISIBLE : View.GONE);
            prefs.edit().putBoolean("sidebar_visible", show).apply();
        });
        for(int id : new int[]{R.id.z3_nav_home,R.id.z3_nav_versions,R.id.z3_nav_downloads,R.id.z3_nav_accounts,R.id.z3_nav_controls,R.id.z3_nav_smart,R.id.z3_nav_files,R.id.z3_nav_settings,R.id.z3_nav_about}) {
            View tab = findViewById(id);
            if (android.os.Build.VERSION.SDK_INT >= 26) tab.setTooltipText(tab.getContentDescription());
        }
        findViewById(R.id.z3_nav_home).setOnClickListener(v -> goZ3Home());
        findViewById(R.id.z3_header_home).setOnClickListener(v -> goZ3Home());
        findViewById(R.id.z3_header_back).setOnClickListener(v -> {
            if (!(getCurrentFragment() instanceof MainMenuFragment) && !getSupportFragmentManager().isStateSaved()) {
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
        findViewById(R.id.z3_nav_versions).setOnClickListener(v -> importZ3Pack());
        findViewById(R.id.z3_nav_downloads).setOnClickListener(v -> openZ3Page(DownloadFragment.class, DownloadFragment.TAG, null));
        findViewById(R.id.z3_nav_accounts).setOnClickListener(v -> exportZ3Pack());
        findViewById(R.id.z3_nav_controls).setOnClickListener(v -> openZ3Page(com.movtery.zalithlauncher.ui.fragment.ControlButtonFragment.class, com.movtery.zalithlauncher.ui.fragment.ControlButtonFragment.TAG, null));
        findViewById(R.id.z3_nav_smart).setOnClickListener(v -> { if (ProgressKeeper.getTaskCount() == 0) com.movtery.zalithlauncher.ui.fragment.Z3SmartTools.show(this); });
        findViewById(R.id.z3_nav_files).setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString(com.movtery.zalithlauncher.ui.fragment.FilesFragment.BUNDLE_LIST_PATH, com.movtery.zalithlauncher.utils.path.PathManager.DIR_GAME_HOME);
            openZ3Page(com.movtery.zalithlauncher.ui.fragment.FilesFragment.class, com.movtery.zalithlauncher.ui.fragment.FilesFragment.TAG, args);
        });
        findViewById(R.id.z3_nav_settings).setOnClickListener(v -> openZ3Page(SettingsFragment.class, SettingsFragment.TAG, null));
        findViewById(R.id.z3_nav_about).setOnClickListener(v -> openZ3Page(com.movtery.zalithlauncher.ui.fragment.AboutFragment.class, com.movtery.zalithlauncher.ui.fragment.AboutFragment.TAG, null));
        updateZ3PageStyle(getCurrentFragment());
    }
    private void goZ3Home() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved() || getCurrentFragment() instanceof MainMenuFragment) return;
        if (ProgressKeeper.getTaskCount() != 0) {
            Toast.makeText(this, R.string.tasks_ongoing, Toast.LENGTH_SHORT).show();
            return;
        }
        Tools.backToMainMenu(this);
    }

    private void updateZ3PageStyle(Fragment page) {
        if (binding == null) return;
        boolean login = page instanceof net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment;
        findViewById(R.id.top_layout).setVisibility(login ? View.GONE : View.VISIBLE);
        findViewById(R.id.z3_nav).setVisibility(!login && getSharedPreferences("z3_ui", MODE_PRIVATE).getBoolean("sidebar_visible", false) ? View.VISIBLE : View.GONE);
        applyZ3Orientation();
        boolean home = page == null || page instanceof MainMenuFragment;
        // Keep the header floating directly over the wallpaper, without a full-width slab.
        binding.appTitleText.setTextColor(0xFFF7FAFF);
        binding.appTitleText.setShadowLayer(2.5f * getResources().getDisplayMetrics().density, 0, 1, 0xCC000000);
        String title = home ? "Z3 Launcher" : page.getClass().getSimpleName().replace("Fragment", "").replaceAll("([a-z])([A-Z])", "$1 $2");
        if (home) {
            android.text.SpannableString brand = new android.text.SpannableString("Z3 Launcher");
            brand.setSpan(new android.text.style.ForegroundColorSpan(z3HeaderAccent), 0, 2, 33);
            brand.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD_ITALIC), 0, 2, 33);
            brand.setSpan(new android.text.style.RelativeSizeSpan(1.3f), 0, 2, 33);
            binding.appTitleText.setText(brand);
        } else {
            binding.appTitleText.setText(title);
        }
        View back = findViewById(R.id.z3_header_back);
        View homeButton = findViewById(R.id.z3_header_home);
        back.setVisibility(home ? View.GONE : View.VISIBLE);
        findViewById(R.id.z3_toggle_sidebar).setVisibility(login ? View.GONE : View.VISIBLE);
        homeButton.setEnabled(!home); homeButton.setAlpha(1f);
        int selected = page instanceof MainMenuFragment ? R.id.z3_nav_home :
                page instanceof AccountFragment ? 0 :
                page instanceof DownloadFragment ? R.id.z3_nav_downloads :
                page instanceof SettingsFragment ? R.id.z3_nav_settings :
                page instanceof com.movtery.zalithlauncher.ui.fragment.VersionsListFragment ? 0 :
                page instanceof com.movtery.zalithlauncher.ui.fragment.ControlButtonFragment ? R.id.z3_nav_controls :
                page instanceof com.movtery.zalithlauncher.ui.fragment.FilesFragment ? R.id.z3_nav_files :
                page instanceof com.movtery.zalithlauncher.ui.fragment.AboutFragment ? R.id.z3_nav_about : 0;
        for (int id : new int[]{R.id.z3_nav_home,R.id.z3_nav_versions,R.id.z3_nav_downloads,R.id.z3_nav_accounts,R.id.z3_nav_controls,R.id.z3_nav_smart,R.id.z3_nav_files,R.id.z3_nav_settings,R.id.z3_nav_about}) {
            View v = findViewById(id); if (v != null) v.setSelected(id == selected);
        }
        binding.containerFragment.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        setPageOpacity(AllSettings.getPageOpacity().getValue());
    }
    public void refreshZ3Wallpaper() { if (binding != null) refreshBackground(); }

    private void processViews() {
        installZ3Navigation();
        refreshBackground();
        setPageOpacity(AllSettings.getPageOpacity().getValue());
        mSettingsButtonWrapper = new SettingsButtonWrapper(binding.settingButton);
        mSettingsButtonWrapper.setOnTypeChangeListener(type -> ViewAnimUtils.setViewAnim(binding.settingButton, Animations.Pulse));
        binding.downloadButton.setOnClickListener(v -> openZ3Page(DownloadFragment.class, DownloadFragment.TAG, null));
        binding.settingButton.setOnClickListener(v -> openZ3Page(SettingsFragment.class, SettingsFragment.TAG, null));
        binding.settingButton.setOnLongClickListener(v -> { openZ3OpacityOptions(); return true; });
        updateZ3PageStyle(getCurrentFragment());

        binding.progressLayout.observe(ProgressLayout.DOWNLOAD_MINECRAFT);
        binding.progressLayout.observe(ProgressLayout.UNPACK_RUNTIME);
        binding.progressLayout.observe(ProgressLayout.INSTALL_RESOURCE);
        binding.progressLayout.observe(ProgressLayout.LOGIN_ACCOUNT);
        binding.progressLayout.observe(ProgressLayout.DOWNLOAD_VERSION_LIST);
        binding.progressLayout.observe(ProgressLayout.CHECKING_MODS);

        binding.noticeGotButton.setOnClickListener(v -> {
            setNotice(false);
            AllSettings.getNoticeDefault().put(false).save();
        });
        new DraggableViewWrapper(binding.noticeLayout, new DraggableViewWrapper.AttributesFetcher() {
            @NonNull
            @Override
            public DraggableViewWrapper.ScreenPixels getScreenPixels() {
                return new DraggableViewWrapper.ScreenPixels(0, 0,
                        currentDisplayMetrics.widthPixels - binding.noticeLayout.getWidth(),
                        currentDisplayMetrics.heightPixels - binding.noticeLayout.getHeight());
            }

            @NonNull
            @Override
            public int[] get() {
                return new int[]{(int) binding.noticeLayout.getX(), (int) binding.noticeLayout.getY()};
            }

            @Override
            public void set(int x, int y) {
                binding.noticeLayout.setX(x);
                binding.noticeLayout.setY(y);
            }
        }).init();

        //愚人节彩蛋
        if (ZHTools.checkDate(4, 1)) binding.hair.setVisibility(View.VISIBLE);
        else binding.hair.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        restoreZ3Fullscreen();
        updateZ3PageStyle(getCurrentFragment());
        setPageOpacity(AllSettings.getPageOpacity().getValue());
        VersionsManager.INSTANCE.refresh("LauncherActivity:onResume", false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(mFragmentCallbackListener, true);
    }

    @Override
    protected void onDestroy() {
        if (binding != null && binding.containerFragment.getViewTreeObserver().isAlive()) {
            binding.containerFragment.getViewTreeObserver().removeOnGlobalLayoutListener(z3PanelLayoutListener);
        }
        super.onDestroy();
        binding.progressLayout.cleanUpObservers();
        ProgressKeeper.removeTaskCountListener(binding.progressLayout);
        ProgressKeeper.removeTaskCountListener(mProgressServiceKeeper);

        getSupportFragmentManager().unregisterFragmentLifecycleCallbacks(mFragmentCallbackListener);
        ContextExecutor.clearActivity();
    }

    private void restoreZ3Fullscreen() {
        if (binding != null && getCurrentFragment() instanceof net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment) return;
        androidx.core.view.WindowInsetsControllerCompat controller = androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) restoreZ3Fullscreen();
    }

    @Override
    public void onAttachedToWindow() {
        LauncherPreferences.computeNotchSize(this);
    }

    private void launchGame(Version version) {
        LocalAccountUtils.checkUsageAllowed(new LocalAccountUtils.CheckResultListener() {
            @Override
            public void onUsageAllowed() {
                preLaunch(LauncherActivity.this, version);
            }

            @Override
            public void onUsageDenied() {
                if (!AllSettings.getLocalAccountReminders().getValue()) {
                    preLaunch(LauncherActivity.this, version);
                } else {
                    LocalAccountUtils.openDialog(LauncherActivity.this, checked -> {
                                LocalAccountUtils.saveReminders(checked);
                                preLaunch(LauncherActivity.this, version);
                            },
                            getString(R.string.account_no_microsoft_account) + getString(R.string.account_purchase_minecraft_account_tip),
                            R.string.account_continue_to_launch_the_game);
                }
            }
        });
    }

    private void checkNotice() {
        checkNotice = TaskExecutors.getDefault().submit(() -> CheckNewNotice.checkNewNotice(noticeInfo -> {
            if (checkNotice.isCancelled() || noticeInfo == null) {
                return;
            }
            //当偏好设置内是开启通知栏 或者 检测到通知编号不为偏好设置里保存的值时，显示通知栏
            if (AllSettings.getNoticeDefault().getValue() ||
                    (noticeInfo.numbering != AllSettings.getNoticeNumbering().getValue())) {
                TaskExecutors.runInUIThread(() -> setNotice(true));
                AllSettings.getNoticeDefault().put(true)
                        .put(AllSettings.getNoticeNumbering(), noticeInfo.numbering)
                        .save();
            }
        }));
    }

    private void setNotice(boolean show) {
        if (show) {
            NoticeInfo noticeInfo = CheckNewNotice.getNoticeInfo();
            if (noticeInfo != null) {
                binding.noticeGotButton.setClickable(true);

                binding.noticeTitleView.setText(noticeInfo.title);
                binding.noticeMessageView.setText(noticeInfo.content);
                binding.noticeDateView.setText(noticeInfo.date);

                Linkify.addLinks(binding.noticeMessageView, Linkify.WEB_URLS);
                binding.noticeMessageView.setMovementMethod(LinkMovementMethod.getInstance());

                noticeAnimPlayer.clearEntries();
                noticeAnimPlayer.apply(new AnimPlayer.Entry(binding.noticeLayout, Animations.BounceEnlarge))
                        .setOnStart(() -> binding.noticeLayout.setVisibility(View.VISIBLE))
                        .start();
            }
        } else {
            binding.noticeGotButton.setClickable(false);

            noticeAnimPlayer.clearEntries();
            noticeAnimPlayer.apply(new AnimPlayer.Entry(binding.noticeLayout, Animations.BounceShrink))
                    .setOnStart(() -> binding.noticeLayout.setVisibility(View.VISIBLE))
                    .setOnEnd(() -> binding.noticeLayout.setVisibility(View.GONE))
                    .start();
        }
    }

    private void refreshBackground() {
        if (binding == null || isDestroyed()) return;
        android.content.SharedPreferences prefs = getSharedPreferences("z3_ui", MODE_PRIVATE);
        int fit = Math.max(0, Math.min(2, prefs.getInt("wallpaper_fit", 0)));
        binding.backgroundView.setScaleType(fit == 1 ? android.widget.ImageView.ScaleType.FIT_CENTER : fit == 2 ? android.widget.ImageView.ScaleType.FIT_XY : android.widget.ImageView.ScaleType.CENTER_CROP);
        binding.backgroundView.setAlpha(Math.max(0.2f, Math.min(1f, prefs.getInt("wallpaper_brightness", 100) / 100f)));
        BackgroundManager.setBackgroundImage(this, BackgroundType.MAIN_MENU, binding.backgroundView, loaded -> refreshTopBarColor());
    }

    /** Sample the actual displayed image, including the packaged default or reset fallback.
     * Draw at a bounded size, never alter the ImageView's drawable bounds permanently.
     * Cache by drawable identity; changing theme mode or opacity does not re-read the file. */
    private WallpaperColorPolicy.Theme wallpaperColors() {
        android.graphics.drawable.Drawable drawable = binding.backgroundView.getDrawable();
        if (drawable == null) return WallpaperColorPolicy.fixed(0xFF65B8FF);
        if (z3SampledWallpaper.get() == drawable) return z3WallpaperColors;
        Bitmap sample = null;
        android.graphics.Rect original = new android.graphics.Rect(drawable.getBounds());
        try {
            final int size = 96;
            sample = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(new android.graphics.Canvas(sample));
            int[] pixels = new int[size * size];
            sample.getPixels(pixels, 0, size, 0, 0, size, size);
            z3WallpaperColors = WallpaperColorPolicy.fromPixels(pixels);
        } catch (RuntimeException error) {
            Logging.e("Z3Wallpaper", "Could not sample wallpaper colors", error);
            z3WallpaperColors = WallpaperColorPolicy.fixed(0xFF65B8FF);
        } finally {
            drawable.setBounds(original);
            if (sample != null) sample.recycle();
        }
        z3SampledWallpaper = new WeakReference<>(drawable);
        return z3WallpaperColors;
    }

    private void refreshTopBarColor() {
        if (binding == null || isDestroyed()) return;
        int mode = getSharedPreferences("z3_ui", MODE_PRIVATE).getInt("color_mode", 1);
        int fixed = mode == 2 ? 0xFFBE9BFF : mode == 3 ? 0xFF79D8A9 : mode == 4 ? 0xFFFF9DB7 : 0xFF65B8FF;
        WallpaperColorPolicy.Theme baseColors = mode == 1 ? wallpaperColors() : WallpaperColorPolicy.fixed(fixed);
        boolean light = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_NO;
        z3Colors = light ? WallpaperColorPolicy.light(baseColors) : baseColors;
        z3HeaderAccent = baseColors.accent;
        z3Accent = z3Colors.accent;
        z3PanelColor = z3Colors.panel;
        if (z3GlassBackdrop != null) z3GlassBackdrop.refresh();
        binding.appTitleText.setTextColor(0xFFF7FAFF);
        updateZ3PageStyle(getCurrentFragment());
        for (int id : new int[]{R.id.download_button, R.id.setting_button, R.id.z3_header_home, R.id.z3_header_back}) {
            ((android.widget.ImageButton)findViewById(id)).setImageTintList(ColorStateList.valueOf(0xFFF7FAFF));
        }
        setPageOpacity(AllSettings.getPageOpacity().getValue());
    }

    @SuppressWarnings("SameParameterValue")
    private Fragment getVisibleFragment(String tag) {
        return checkFragmentAvailability(getSupportFragmentManager().findFragmentByTag(tag));
    }

    private Fragment getVisibleFragment(int id) {
        return checkFragmentAvailability(getSupportFragmentManager().findFragmentById(id));
    }

    private Fragment getCurrentFragment() {
        return getVisibleFragment(binding.containerFragment.getId());
    }

    private Fragment checkFragmentAvailability(Fragment fragment) {
        if (fragment != null && fragment.isVisible()) {
            return fragment;
        }
        return null;
    }

    private void checkNotificationPermission() {
        if (AllSettings.getSkipNotificationPermissionCheck().getValue() || ZHTools.checkForNotificationPermission()) {
            return;
        }

        if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)) {
            showNotificationPermissionReasoning();
            return;
        }
        askForNotificationPermission(null);
    }

    private void showNotificationPermissionReasoning() {
        new TipDialog.Builder(this)
                .setTitle(R.string.notification_permission_dialog_title)
                .setMessage(getString(R.string.notification_permission_dialog_text, InfoDistributor.APP_NAME, InfoDistributor.APP_NAME))
                .setConfirmClickListener(checked -> askForNotificationPermission(null))
                .setCancelClickListener(this::handleNoNotificationPermission)
                .showDialog();
    }

    private void handleNoNotificationPermission() {
        AllSettings.getSkipNotificationPermissionCheck().put(true).save();
        Toast.makeText(this, R.string.notification_permission_toast, Toast.LENGTH_LONG).show();
    }

    public void askForNotificationPermission(Runnable onSuccessRunnable) {
        if (Build.VERSION.SDK_INT < 33) return;
        if (onSuccessRunnable != null) {
            mRequestNotificationPermissionRunnable = new WeakReference<>(onSuccessRunnable);
        }
        mRequestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    // Apply only drawable alpha, not View alpha: like Zalith 1's live slider,
    // but keep Z3 labels and icons readable. Handle ripple and wrapper contents too.
    private void styleZ3PanelDrawable(android.graphics.drawable.Drawable bg, int opacity, boolean group) {
        if (bg == null) return;
        if (bg instanceof android.graphics.drawable.RippleDrawable) {
            android.graphics.drawable.RippleDrawable ripple = (android.graphics.drawable.RippleDrawable) bg;
            Integer lastAccent = z3RippleAccent.get(ripple);
            if (lastAccent == null || lastAccent != z3Accent) {
                ripple.setColor(ColorStateList.valueOf((z3Accent & 0x00FFFFFF) | 0x40000000));
                z3RippleAccent.put(ripple, z3Accent);
            }
            for (int i = 0; i < ripple.getNumberOfLayers(); i++) {
                if (ripple.getId(i) != android.R.id.mask) {
                    styleZ3PanelDrawable(ripple.getDrawable(i), opacity, group);
                }
            }
        } else if (bg instanceof android.graphics.drawable.InsetDrawable) {
            styleZ3PanelDrawable(((android.graphics.drawable.InsetDrawable) bg).getDrawable(), opacity, group);
        } else if (bg instanceof android.graphics.drawable.LayerDrawable) {
            android.graphics.drawable.LayerDrawable layers = (android.graphics.drawable.LayerDrawable) bg;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (layers.getId(i) != android.R.id.mask) styleZ3PanelDrawable(layers.getDrawable(i), opacity, group);
            }
        } else if (bg instanceof android.graphics.drawable.GradientDrawable) {
            android.graphics.drawable.GradientDrawable shape = (android.graphics.drawable.GradientDrawable) bg;
            ColorStateList fill = shape.getColor();
            int originalFill = fill == null ? 0 : fill.getDefaultColor();
            // Only replace the fixed Z3 hero gradient and Z3 card/frame borders.
            // Do not recolor unrelated gradients or transparent containers.
            Integer tonal = z3TonalShapes.get(shape);
            if (tonal == null) {
                int[] gradient = shape.getColors();
                if (gradient != null && gradient.length == 2 && gradient[0] == 0xFF102B53 && gradient[1] == 0xFF080E1B) tonal = 2;
                else if (originalFill == 0xFF111C2D || originalFill == 0x120A1324) tonal = 1;
                else tonal = 0;
                z3TonalShapes.put(shape, tonal);
            }
            if (tonal == 2) {
                int[] colors = shape.getColors();
                if (colors == null || colors[0] != z3Colors.active || colors[1] != z3Colors.panel)
                    shape.setColors(new int[]{z3Colors.active, z3Colors.panel});
            } else if (fill != null && android.graphics.Color.alpha(originalFill) != 0 && originalFill != z3PanelColor) {
                shape.setColor(z3PanelColor);
            }
            // Apply the outline only when the theme changes; the next layout can be a no-op.
            if (tonal > 0 && !java.util.Objects.equals(z3RippleAccent.get(shape), z3Accent)) {
                shape.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), z3Colors.outline);
                z3RippleAccent.put(shape, z3Accent);
            }
            // Never replace a transparent fill or a real gradient with an opaque solid.
            int softened = GlassStylePolicy.contentPanelAlpha(opacity);
            if (shape.getAlpha() != softened) shape.setAlpha(softened);
        } else if (bg instanceof android.graphics.drawable.ColorDrawable && group) {
            android.graphics.drawable.ColorDrawable color = (android.graphics.drawable.ColorDrawable) bg;
            // RGB remains nonzero even after setAlpha(0); restore on the next slider move.
            if (color.getColor() != android.graphics.Color.TRANSPARENT) {
                int softened = GlassStylePolicy.contentPanelAlpha(opacity);
                int expected = (z3PanelColor & 0x00FFFFFF) | (softened << 24);
                if (color.getColor() == expected) return;
                color.setColor(z3PanelColor);
                color.setAlpha(softened);
            }
        } else if (bg instanceof android.graphics.drawable.StateListDrawable) {
            if (bg.getAlpha() != opacity) bg.setAlpha(opacity);
        }
    }

    private boolean isZ3NavigationButton(int id) {
        return id == R.id.z3_header_home || id == R.id.z3_header_back ||
            id == R.id.z3_nav_home || id == R.id.z3_nav_versions || id == R.id.z3_nav_downloads ||
            id == R.id.z3_nav_accounts || id == R.id.z3_nav_controls || id == R.id.z3_nav_smart ||
            id == R.id.z3_nav_files || id == R.id.z3_nav_settings || id == R.id.z3_nav_about;
    }

    private android.graphics.drawable.GradientDrawable navigationHighlight() {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(z3Colors.active);
        shape.setCornerRadius(10 * getResources().getDisplayMetrics().density);
        shape.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), z3Colors.outline);
        return shape;
    }

    private void applyZ3ControlColors(View view) {
        if (!(view instanceof android.widget.CompoundButton) && !(view instanceof android.widget.ProgressBar) &&
            !(view instanceof com.google.android.material.tabs.TabLayout)) return;
        if (java.util.Objects.equals(z3ControlAccent.get(view), z3Accent)) return;
        ColorStateList accent = ColorStateList.valueOf(z3Accent);
        ColorStateList state = new ColorStateList(
            new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{android.R.attr.state_checked}, new int[]{}},
            new int[]{0x6687919B, z3Accent, 0xFF87919B});
        if (view instanceof android.widget.CompoundButton) {
            ((android.widget.CompoundButton) view).setButtonTintList(state);
            if (view instanceof android.widget.Switch) {
                ((android.widget.Switch) view).setThumbTintList(state);
                ((android.widget.Switch) view).setTrackTintList(state.withAlpha(100));
            } else if (view instanceof androidx.appcompat.widget.SwitchCompat) {
                ((androidx.appcompat.widget.SwitchCompat) view).setThumbTintList(state);
                ((androidx.appcompat.widget.SwitchCompat) view).setTrackTintList(state.withAlpha(100));
            }
        }
        if (view instanceof android.widget.ProgressBar) {
            android.widget.ProgressBar progress = (android.widget.ProgressBar) view;
            progress.setProgressTintList(accent);
            progress.setIndeterminateTintList(accent);
            if (view instanceof android.widget.SeekBar) ((android.widget.SeekBar) view).setThumbTintList(accent);
        }
        if (view instanceof com.google.android.material.tabs.TabLayout) {
            com.google.android.material.tabs.TabLayout tabs = (com.google.android.material.tabs.TabLayout) view;
            tabs.setSelectedTabIndicatorColor(z3Accent);
            ColorStateList current = tabs.getTabTextColors();
            if (current != null) tabs.setTabTextColors(current.getDefaultColor(), z3Accent);
        }
        z3ControlAccent.put(view, z3Accent);
    }

    private void applyZ3ContentColors(View view) {
        int id = view.getId();
        // The rail and toggle have vector icons with baked-in blue. Explicit tint follows every wallpaper.
        if (view instanceof android.widget.ImageView &&
                (isZ3NavigationButton(id) || id == R.id.z3_toggle_sidebar ||
                id == R.id.z3_account_chevron || id == R.id.z3_version_chevron ||
                id == R.id.manager_profile_button || id == R.id.z3_home_more ||
                id == R.id.download_button || id == R.id.setting_button)) {
            android.widget.ImageView image = (android.widget.ImageView) view;
            ColorStateList tint = image.getImageTintList();
            // Floating header has no panel, so use a high-contrast neutral tint.
            int color = id == R.id.z3_header_home || id == R.id.z3_header_back || id == R.id.download_button || id == R.id.setting_button
                ? 0xFFF7FAFF : z3Accent;
            if (tint == null || tint.getDefaultColor() != color) image.setImageTintList(ColorStateList.valueOf(color));
        }
        if (view instanceof android.widget.TextView) {
            android.widget.TextView text = (android.widget.TextView) view;
            Integer role = z3TextRoles.get(text);
            if (role == null) {
                int original = text.getCurrentTextColor();
                if (id == R.id.user_name || id == R.id.version_name || id == R.id.play_button ||
                    original == 0xFFE6F0FF || original == 0xFFF2F7FF) role = 1;
                else if (id == R.id.account_type || id == R.id.version_info ||
                    original == 0xFF9DB6D7 || original == 0xFFAFC3DE) role = 2;
                else role = 0;
                z3TextRoles.put(text, role);
            }
            if (role > 0) {
                int color = role == 1 ? z3Colors.text : z3Colors.secondary;
                if (text.getCurrentTextColor() != color) text.setTextColor(color);
                if (isHomeControl(view)) {
                    boolean light = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        == android.content.res.Configuration.UI_MODE_NIGHT_NO;
                    int shadow = light ? 0xBFFFFFFF : 0xBF000000;
                    float radius = 1.5f * getResources().getDisplayMetrics().density;
                    if (text.getShadowColor() != shadow || text.getShadowRadius() != radius) text.setShadowLayer(radius, 0, 1, shadow);
                }
            }
        }
    }

    public void applyZ3Appearance(View view) { styleZ3Panels(view, z3PanelOpacity); }

    private boolean isHomeControl(View view) {
        for (View candidate = view; candidate != null;) {
            if (candidate.getId() == R.id.launcher_menu) return true;
            android.view.ViewParent parent = candidate.getParent();
            candidate = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private boolean isGlassPanel(View view) {
        int id = view.getId();
        if (id == R.id.z3_nav || id == R.id.z3_toggle_sidebar || "z3_glass_panel".equals(view.getTag())) return true;
        if (!isHomeControl(view)) return false;
        // Portrait has a shared version-card wrapper, unlike the landscape variant.
        if ((id == R.id.version || id == R.id.manager_profile_button) &&
            view.getParent() instanceof View && ((View) view.getParent()).getId() == R.id.z3_version_card) return false;
        return id == R.id.z3_account_card || id == R.id.z3_version_card || id == R.id.version ||
            id == R.id.play_button || id == R.id.manager_profile_button || id == R.id.z3_home_more;
    }

    private void styleGlassPanel(View view, int opacity) {
        if (z3GlassBackdrop == null) return;
        FrostedPanelDrawable glass;
        if (view.getBackground() instanceof FrostedPanelDrawable) glass = (FrostedPanelDrawable) view.getBackground();
        else {
            float density = getResources().getDisplayMetrics().density;
            glass = new FrostedPanelDrawable(z3GlassBackdrop, view, (view.getId() == R.id.play_button ? 14 : 12) * density, Math.max(1, density));
            view.setBackgroundTintList(null);
            view.setBackground(glass);
        }
        int tint = view.getId() == R.id.play_button ? z3Colors.active : z3PanelColor;
        glass.setTone(tint, z3HeaderAccent);
        glass.setAlpha(opacity);
    }

    private android.graphics.drawable.GradientDrawable adaptiveListSurface(boolean active) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(active ? z3Colors.active : z3Colors.panel);
        float density = getResources().getDisplayMetrics().density;
        shape.setCornerRadius(9 * density);
        shape.setStroke(Math.max(1, Math.round(density)), z3Colors.outline);
        return shape;
    }

    private void styleAdaptiveListItem(View view, int opacity) {
        android.graphics.drawable.Drawable bg = view.getBackground();
        int paletteKey = java.util.Objects.hash(z3Colors.panel, z3Colors.active, z3Colors.outline);
        if (!java.util.Objects.equals(z3ListAccent.get(view), paletteKey) || !(bg instanceof android.graphics.drawable.StateListDrawable)) {
            android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
            states.addState(new int[]{-android.R.attr.state_enabled}, adaptiveListSurface(false));
            states.addState(new int[]{android.R.attr.state_pressed}, adaptiveListSurface(true));
            states.addState(new int[]{android.R.attr.state_selected}, adaptiveListSurface(true));
            states.addState(new int[]{android.R.attr.state_focused}, adaptiveListSurface(true));
            states.addState(new int[]{}, adaptiveListSurface(false));
            view.setBackgroundTintList(null);
            view.setBackground(states);
            z3ListAccent.put(view, paletteKey);
            bg = states;
        }
        int alpha = GlassStylePolicy.contentPanelAlpha(opacity);
        if (bg.getAlpha() != alpha) bg.setAlpha(alpha);
    }

    private void styleZ3Panels(View view, int opacity) {
        if (view == null || view.getVisibility() == View.GONE) return;
        android.graphics.drawable.Drawable bg = view.getBackground();
        if ("z3_adaptive_item".equals(view.getTag())) {
            styleAdaptiveListItem(view, opacity);
        } else if (isZ3NavigationButton(view.getId())) {
            if (!java.util.Objects.equals(z3NavAccent.get(view), z3Accent) || !(bg instanceof android.graphics.drawable.StateListDrawable)) {
                android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
                states.addState(new int[]{android.R.attr.state_selected}, navigationHighlight());
                states.addState(new int[]{android.R.attr.state_pressed}, navigationHighlight());
                states.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
                view.setBackground(states);
                view.setBackgroundTintList(null);
                z3NavAccent.put(view, z3Accent);
                bg = states;
            }
            if (bg.getAlpha() != opacity) bg.setAlpha(opacity);
        } else if (isGlassPanel(view)) {
            styleGlassPanel(view, opacity);
        } else if (view.getId() != R.id.launcher_menu && bg != null) {
            styleZ3PanelDrawable(bg.mutate(), opacity, view instanceof android.view.ViewGroup);
        }
        applyZ3ControlColors(view);
        applyZ3ContentColors(view);
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup)view;
            for (int n=0; n<group.getChildCount(); n++) styleZ3Panels(group.getChildAt(n), opacity);
        }
    }

    private void setPageOpacity(int pageOpacity) {
        if (binding == null) return;
        binding.containerFragment.setAlpha(1f);
        binding.topLayout.setAlpha(1f);
        z3PanelOpacity = com.movtery.zalithlauncher.ui.UiOpacityPolicy.alpha(pageOpacity);
        if (!(getCurrentFragment() instanceof net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment)) {
            styleZ3Panels(binding.containerFragment, z3PanelOpacity);
            styleZ3Panels(binding.topLayout, z3PanelOpacity);
            styleZ3Panels(findViewById(R.id.z3_nav), z3PanelOpacity);
            styleZ3Panels(findViewById(R.id.z3_toggle_sidebar), z3PanelOpacity);
        }
    }
}
