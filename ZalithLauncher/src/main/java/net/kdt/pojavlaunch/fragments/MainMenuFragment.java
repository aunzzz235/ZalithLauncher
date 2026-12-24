package net.kdt.pojavlaunch.fragments;

import static com.movtery.zalithlauncher.event.single.RefreshVersionsEvent.MODE.END;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.anim.AnimPlayer;
import com.movtery.anim.animations.Animations;
import com.movtery.zalithlauncher.InfoCenter;
import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.databinding.FragmentLauncherBinding;
import com.movtery.zalithlauncher.event.single.AccountUpdateEvent;
import com.movtery.zalithlauncher.event.single.LaunchGameEvent;
import com.movtery.zalithlauncher.event.single.RefreshVersionsEvent;
import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.utils.VersionIconUtils;
import com.movtery.zalithlauncher.feature.version.VersionInfo;
import com.movtery.zalithlauncher.feature.version.VersionsManager;
import com.movtery.zalithlauncher.task.TaskExecutors;
import com.movtery.zalithlauncher.ui.fragment.AboutFragment;
import com.movtery.zalithlauncher.ui.fragment.ControlButtonFragment;
import com.movtery.zalithlauncher.ui.fragment.FilesFragment;
import com.movtery.zalithlauncher.ui.fragment.FragmentWithAnim;
import com.movtery.zalithlauncher.ui.fragment.VersionManagerFragment;
import com.movtery.zalithlauncher.ui.fragment.VersionsListFragment;
import com.movtery.zalithlauncher.ui.subassembly.account.AccountViewWrapper;
import com.movtery.zalithlauncher.utils.path.PathManager;
import com.movtery.zalithlauncher.utils.ZHTools;
import com.movtery.zalithlauncher.utils.anim.ViewAnimUtils;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public class MainMenuFragment extends FragmentWithAnim {
    public static final String TAG = "MainMenuFragment";
    private FragmentLauncherBinding binding;
    private final androidx.activity.result.ActivityResultLauncher<String[]> rawPackPicker =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null || !isAdded()) return;
                Version target = VersionsManager.INSTANCE.getCurrentVersion();
                if (target == null || !target.isValid() || !target.isIsolation() || isTaskRunning()) {
                    Toast.makeText(requireContext(), R.string.z3_import_requires_instance, Toast.LENGTH_LONG).show();
                    return;
                }
                android.app.Activity activity = requireActivity();
                new androidx.appcompat.app.AlertDialog.Builder(activity)
                        .setTitle(R.string.z3_import_zip)
                        .setMessage(getString(R.string.z3_import_confirm, target.getVersionName()))
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                            if (isTaskRunning()) return;
                            binding.rawPackButton.setEnabled(false);
                            binding.playButton.setEnabled(false);
                            new Thread(() -> {
                                String message;
                                try {
                                    int count = com.movtery.zalithlauncher.feature.mod.modpack.install.RawPackImporter.importInto(
                                            activity.getContentResolver(), uri, target.getGameDir());
                                    message = activity.getString(R.string.z3_import_complete, count);
                                } catch (Exception error) {
                                    message = activity.getString(R.string.z3_import_failed, error.getMessage());
                                }
                                final String result = message;
                                activity.runOnUiThread(() -> {
                                    if (!isAdded() || getView() == null) return;
                                    binding.rawPackButton.setEnabled(true);
                                    binding.playButton.setEnabled(true);
                                    Toast.makeText(activity, result, Toast.LENGTH_LONG).show();
                                });
                            }, "Z3 ZIP import").start();
                        }).show();
            });
    private AccountViewWrapper accountViewWrapper;

    public MainMenuFragment() {
        super(R.layout.fragment_launcher);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLauncherBinding.inflate(getLayoutInflater());
        accountViewWrapper = new AccountViewWrapper(this, binding.viewAccount);
        accountViewWrapper.refreshAccountInfo();
        binding.viewAccount.userName.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.primary_text));
        binding.viewAccount.accountType.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.black_or_white));
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.aboutText.setText(InfoCenter.replaceName(requireActivity(), R.string.about_tab));
        binding.aboutButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, AboutFragment.class, AboutFragment.TAG, null));
        binding.customControlButton.setVisibility(View.GONE);
        binding.customControlButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, ControlButtonFragment.class, ControlButtonFragment.TAG, null));
        binding.playButton.setBackgroundResource(R.drawable.z3_play_button);
        binding.playButton.setBackgroundTintList(null);
        binding.playButton.setStateListAnimator(null);
        binding.playButton.setTranslationZ(0);
        binding.z3HomeMore.setOnClickListener(v -> {
            final android.view.View[] actions = {binding.z3Downloads, binding.z3Mods, binding.z3Packs, binding.z3Resources, binding.z3Shaders, binding.z3Worlds, binding.rawPackButton, binding.installJarButton, binding.openMainDirButton, binding.shareLogsButton, binding.z3SmartTools, binding.customControlButton, binding.aboutButton};
            String[] labels = {"Downloads", "Mods", "Modpacks", "Resource packs", "Shaders", "Worlds", "Import ZIP", "Run JAR installer", "File manager", "Share logs", "Smart Tools", "Controls", "About"};
            android.content.Context context = requireActivity();
            float density = context.getResources().getDisplayMetrics().density;
            android.widget.ScrollView scroll = new android.widget.ScrollView(context);
            android.widget.LinearLayout panel = new android.widget.LinearLayout(context);
            panel.setOrientation(android.widget.LinearLayout.VERTICAL);
            panel.setPadding((int)(12*density), (int)(8*density), (int)(12*density), (int)(8*density));
            scroll.addView(panel);
            androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(context, R.style.CustomAlertDialogTheme).setTitle(R.string.z3_more).setView(scroll).setNegativeButton(android.R.string.cancel, null).create();
            for (int i = 0; i < labels.length; i += 2) {
                android.widget.LinearLayout row = new android.widget.LinearLayout(context);
                row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                panel.addView(row);
                for (int k = i; k < Math.min(i+2, labels.length); k++) {
                    final int index = k;
                    android.widget.TextView tile = new android.widget.TextView(context);
                    tile.setText(labels[k]);
                    tile.setTextColor(0xFFE6F0FF);
                    tile.setTextSize(13);
                    tile.setGravity(android.view.Gravity.CENTER);
                    tile.setPadding(8, 4, 8, 4);
                    tile.setBackgroundResource(R.drawable.z3_glass);
                    android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(0, (int)(42*density), 1f);
                    lp.setMargins((int)(4*density), (int)(4*density), (int)(4*density), (int)(4*density));
                    row.addView(tile, lp);
                    tile.setOnClickListener(item -> { dialog.dismiss(); actions[index].performClick(); });
                }
            }
            if (context instanceof net.kdt.pojavlaunch.LauncherActivity)
                ((net.kdt.pojavlaunch.LauncherActivity) context).applyZ3Appearance(panel);
            dialog.show();
        });
        binding.z3SmartTools.setOnClickListener(v -> {
            if (!isTaskRunning()) com.movtery.zalithlauncher.ui.fragment.Z3SmartTools.show(requireActivity());
        });
        binding.z3Versions.setOnClickListener(v -> binding.version.performClick());
        binding.z3Downloads.setOnClickListener(v -> openDownloads(0));
        binding.z3Mods.setOnClickListener(v -> openDownloads(0));
        binding.z3Packs.setOnClickListener(v -> openDownloads(1));
        binding.z3Resources.setOnClickListener(v -> openDownloads(2));
        binding.z3Worlds.setOnClickListener(v -> openDownloads(3));
        binding.z3Shaders.setOnClickListener(v -> openDownloads(4));
        binding.rawPackButton.setOnClickListener(v -> {
            if (!isTaskRunning()) rawPackPicker.launch(new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        });
        binding.openMainDirButton.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString(FilesFragment.BUNDLE_LIST_PATH, PathManager.DIR_GAME_HOME);
            ZHTools.swapFragmentWithAnim(this, FilesFragment.class, FilesFragment.TAG, bundle);
        });
        binding.installJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
        binding.installJarButton.setOnLongClickListener(v -> {
            runInstallerWithConfirmation(true);
            return true;
        });
        binding.shareLogsButton.setOnClickListener(v -> ZHTools.shareLogs(requireActivity()));

        binding.version.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ZHTools.swapFragmentWithAnim(this, VersionsListFragment.class, VersionsListFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.version, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });
        binding.managerProfileButton.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ViewAnimUtils.setViewAnim(binding.managerProfileButton, Animations.Pulse);
                ZHTools.swapFragmentWithAnim(this, VersionManagerFragment.class, VersionManagerFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.managerProfileButton, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });

        binding.playButton.setOnClickListener(v -> EventBus.getDefault().post(new LaunchGameEvent()));

        binding.versionName.setSelected(true);
        binding.versionInfo.setSelected(true);

        refreshCurrentVersion();
    }

    private void openDownloads(int category) {
        Bundle args = new Bundle();
        args.putInt("z3_category", category);
        ZHTools.swapFragmentWithAnim(this, com.movtery.zalithlauncher.ui.fragment.DownloadFragment.class, com.movtery.zalithlauncher.ui.fragment.DownloadFragment.TAG, args);
    }

    private void refreshCurrentVersion() {
        Version version = VersionsManager.INSTANCE.getCurrentVersion();

        int versionInfoVisibility;
        if (version != null) {
            binding.versionName.setText(version.getVersionName());
            VersionInfo versionInfo = version.getVersionInfo();
            if (versionInfo != null) {
                binding.versionInfo.setText(versionInfo.getInfoString());
                versionInfoVisibility = View.VISIBLE;
            } else versionInfoVisibility = View.GONE;

            new VersionIconUtils(version).start(binding.versionIcon);
            binding.managerProfileButton.setVisibility(View.VISIBLE);
        } else {
            binding.versionName.setText(R.string.version_no_versions);
            binding.managerProfileButton.setVisibility(View.GONE);
            versionInfoVisibility = View.GONE;
        }
        binding.versionInfo.setVisibility(versionInfoVisibility);
    }

    @Subscribe()
    public void event(RefreshVersionsEvent event) {
        if (event.getMode() == END) {
            TaskExecutors.runInUIThread(this::refreshCurrentVersion);
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(AccountUpdateEvent event) {
        if (accountViewWrapper != null) accountViewWrapper.refreshAccountInfo();
    }

    @Override
    public void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
    }

    @Override
    public void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0)
            Tools.installMod(requireActivity(), isCustomArgs);
        else
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }

    @Override
    public void slideIn(AnimPlayer animPlayer) {
        animPlayer.apply(new AnimPlayer.Entry(binding.launcherMenu, Animations.BounceInDown))
                .apply(new AnimPlayer.Entry(binding.playLayout, Animations.BounceInLeft))
                .apply(new AnimPlayer.Entry(binding.playButtonsLayout, Animations.BounceEnlarge));
    }

    @Override
    public void slideOut(AnimPlayer animPlayer) {
        animPlayer.apply(new AnimPlayer.Entry(binding.launcherMenu, Animations.FadeOutUp))
                .apply(new AnimPlayer.Entry(binding.playLayout, Animations.FadeOutRight))
                .apply(new AnimPlayer.Entry(binding.playButtonsLayout, Animations.BounceShrink));
    }
}
