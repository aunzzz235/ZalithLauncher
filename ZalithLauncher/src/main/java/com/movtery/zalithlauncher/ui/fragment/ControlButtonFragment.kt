package com.movtery.zalithlauncher.ui.fragment

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import com.getkeepsafe.taptargetview.TapTargetSequence
import com.movtery.anim.AnimPlayer
import com.movtery.anim.animations.Animations
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.databinding.FragmentControlManagerBinding
import com.movtery.zalithlauncher.event.sticky.FileSelectorEvent
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.task.Task
import com.movtery.zalithlauncher.task.TaskExecutors
import com.movtery.zalithlauncher.ui.dialog.EditControlInfoDialog
import com.movtery.zalithlauncher.ui.dialog.FilesDialog
import com.movtery.zalithlauncher.ui.dialog.FilesDialog.FilesButton
import com.movtery.zalithlauncher.ui.dialog.TipDialog
import com.movtery.zalithlauncher.ui.subassembly.customcontrols.ControlInfoData
import com.movtery.zalithlauncher.ui.subassembly.customcontrols.ControlSelectedListener
import com.movtery.zalithlauncher.ui.subassembly.customcontrols.ControlsListViewCreator
import com.movtery.zalithlauncher.ui.subassembly.customcontrols.EditControlData.Companion.createNewControlFile
import com.movtery.zalithlauncher.ui.subassembly.view.SearchViewWrapper
import com.movtery.zalithlauncher.utils.NewbieGuideUtils
import com.movtery.zalithlauncher.utils.path.PathManager
import com.movtery.zalithlauncher.utils.ZHTools
import com.movtery.zalithlauncher.utils.anim.AnimUtils.Companion.setVisibilityAnim
import com.movtery.zalithlauncher.utils.file.FileTools
import com.movtery.zalithlauncher.utils.file.PasteFile
import net.kdt.pojavlaunch.CustomControlsActivity
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.customcontrols.Z3ControlImporter
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension
import org.greenrobot.eventbus.EventBus
import java.io.File

class ControlButtonFragment : FragmentWithAnim(R.layout.fragment_control_manager) {
    companion object {
        const val TAG: String = "ControlButtonFragment"
        const val BUNDLE_SELECT_CONTROL: String = "bundle_select_control"
    }

    private lateinit var binding: FragmentControlManagerBinding
    private lateinit var controlsListViewCreator: ControlsListViewCreator
    private lateinit var mSearchViewWrapper: SearchViewWrapper
    private var openDocumentLauncher: ActivityResultLauncher<Any>? = null
    private var mSelectControl = false
    private var exportSource: File? = null
    private val exportControlLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val source = exportSource
        exportSource = null
        if (uri != null && source != null && isAdded) {
            val context = requireContext()
            runCatching {
                val root = File(PathManager.DIR_CTRLMAP_PATH).canonicalFile
                val canonical = source.canonicalFile
                if (!canonical.path.startsWith(root.path + File.separator) || !canonical.isFile || canonical.length() > 2L * 1024 * 1024)
                    throw java.io.IOException("Invalid control source")
                val output = context.contentResolver.openOutputStream(uri, "w") ?: throw java.io.IOException("Cannot open destination")
                output.use { out -> canonical.inputStream().use { it.copyTo(out) } }
                Toast.makeText(context, "Control exported", Toast.LENGTH_SHORT).show()
            }.onFailure { Tools.showErrorRemote(it) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openDocumentLauncher = registerForActivityResult(OpenDocumentWithExtension("json", true)) { uris: List<Uri>? ->
            uris?.let { uriList ->
                val context = requireContext()
                val dialog = ZHTools.showTaskRunningDialog(context)
                val converted = mutableListOf<Z3ControlImporter.Result>()
                val failures = mutableListOf<String>()
                Task.runTask {
                    uriList.forEach { uri ->
                        runCatching {
                            val result = Z3ControlImporter.read(context, uri)
                            if (result == null) {
                                FileTools.copyFileInBackground(context, uri, File(PathManager.DIR_CTRLMAP_PATH).absolutePath)
                            } else converted.add(result)
                        }.onFailure { failures.add(it.message ?: "Invalid control file") }
                    }
                }.ended(TaskExecutors.getAndroidUI()) {
                    if (!isAdded || view == null) return@ended
                    controlsListViewCreator.refresh()
                    if (converted.isNotEmpty() || failures.isNotEmpty()) {
                        val summary = (converted.map { it.summary() } + failures.map { "Import failed: $it" }).joinToString("\n\n")
                        val preview = androidx.appcompat.app.AlertDialog.Builder(requireContext())
                            .setTitle("Control import preview")
                            .setMessage(summary)
                            .setNegativeButton(android.R.string.cancel, null)
                        if (converted.isNotEmpty()) preview.setPositiveButton("Save converted layouts") { _, _ ->
                            runCatching {
                                converted.forEach { it.save(File(PathManager.DIR_CTRLMAP_PATH)) }
                                controlsListViewCreator.refresh()
                                Toast.makeText(requireContext(), "Imported. Open editor to review layout.", Toast.LENGTH_LONG).show()
                            }.onFailure { Tools.showErrorRemote(it) }
                        }
                        preview.show()
                    } else Toast.makeText(context, getString(R.string.file_added), Toast.LENGTH_SHORT).show()
                }.onThrowable { e ->
                    Tools.showErrorRemote(e)
                }.finallyTask(TaskExecutors.getAndroidUI()) {
                    dialog.dismiss()
                }.execute()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentControlManagerBinding.inflate(layoutInflater)
        controlsListViewCreator = ControlsListViewCreator(requireContext(), binding.recyclerView)
        mSearchViewWrapper = SearchViewWrapper(this)
        return binding.root
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        initViews()
        parseBundle()
        binding.z3ExportControl.setOnClickListener {
            val root = File(PathManager.DIR_CTRLMAP_PATH).canonicalFile
            val files = root.listFiles()?.filter { it.isFile && it.extension.equals("json", true) && it.canonicalFile.parentFile == root }?.sortedBy { it.name } ?: emptyList()
            if (files.isEmpty()) {
                Toast.makeText(requireContext(), "No control layouts found", Toast.LENGTH_SHORT).show()
            } else androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Export control layout")
                .setItems(files.map { it.name }.toTypedArray()) { _, index ->
                    exportSource = files[index]
                    exportControlLauncher.launch(files[index].name)
                }.show()
        }

        controlsListViewCreator.apply {
            setSelectedListener(object : ControlSelectedListener() {
                override fun onItemSelected(file: File) {
                    if (mSelectControl) {
                        EventBus.getDefault().postSticky(FileSelectorEvent(removeLockPath(file.absolutePath)))
                        Tools.removeCurrentFragment(requireActivity())
                    } else {
                        if (file.isFile) showDialog(file)
                    }
                }

                override fun onItemLongClick(file: File) {
                    TipDialog.Builder(requireContext())
                        .setTitle(R.string.pedit_control)
                        .setMessage(R.string.controls_set_default_message)
                        .setConfirmClickListener {
                            val absolutePath = file.absolutePath
                            AllSettings.defaultCtrl.put(absolutePath).save()
                        }.showDialog()
                }
            })

            setRefreshListener {
                val show = itemCount == 0
                setVisibilityAnim(binding.nothingText, show)
            }
        }

        binding.operateView.apply {
            returnButton.setOnClickListener { ZHTools.onBackPressed(requireActivity()) }

            pasteButton.setOnClickListener {
                PasteFile.getInstance().pasteFiles(
                    requireActivity(),
                    File(PathManager.DIR_CTRLMAP_PATH),
                    null,
                    Task.runTask(TaskExecutors.getAndroidUI()) {
                        pasteButton.visibility = View.GONE
                        controlsListViewCreator.refresh()
                    }
                )
            }

            addFileButton.setOnClickListener {
                val suffix = ".json"
                Toast.makeText(requireActivity(), String.format(getString(R.string.file_add_file_tip), suffix), Toast.LENGTH_SHORT).show()
                openDocumentLauncher?.launch(suffix)
            } //限制.json文件

            createFolderButton.setOnClickListener {
                val editControlInfoDialog = EditControlInfoDialog(requireContext(), true, null, ControlInfoData())
                editControlInfoDialog.setTitle(getString(R.string.controls_create_new))
                editControlInfoDialog.setOnConfirmClickListener { fileName: String, controlInfoData: ControlInfoData ->
                    val file = File(File(PathManager.DIR_CTRLMAP_PATH).absolutePath, "$fileName.json")
                    if (file.exists()) { //检查文件是否已经存在
                        editControlInfoDialog.fileNameEditBox.error =
                            getString(R.string.file_rename_exitis)
                        return@setOnConfirmClickListener
                    }

                    //创建布局文件
                    createNewControlFile(requireContext(), file, controlInfoData)

                    controlsListViewCreator.refresh()
                    editControlInfoDialog.dismiss()
                }
                editControlInfoDialog.show()
            }

            searchButton.setOnClickListener { mSearchViewWrapper.setVisibility() }
            refreshButton.setOnClickListener { controlsListViewCreator.refresh() }
        }

        controlsListViewCreator.listAtPath()

        startNewbieGuide()
    }

    private fun removeLockPath(path: String?): String {
        return path!!.replace(PathManager.DIR_CTRLMAP_PATH, ".")
    }

    private fun showDialog(file: File) {
        val filesButton = FilesButton()
        filesButton.setButtonVisibility(true, true, true, true, true, true)
        filesButton.setMessageText(getString(R.string.file_message))
        filesButton.setMoreButtonText(getString(R.string.generic_edit))

        val filesDialog = FilesDialog(requireContext(), filesButton,
            Task.runTask(TaskExecutors.getAndroidUI()) {
                controlsListViewCreator.refresh()
            },
            controlsListViewCreator.fullPath, file
        )

        filesDialog.setCopyButtonClick { binding.operateView.pasteButton.visibility = View.VISIBLE }

        filesDialog.setMoreButtonClick {
            if (!isTaskRunning()) {
                val intent = Intent(requireContext(), CustomControlsActivity::class.java)
                val bundle = Bundle()
                bundle.putString(CustomControlsActivity.BUNDLE_CONTROL_PATH, file.absolutePath)
                intent.putExtras(bundle)

                startActivity(intent)
            } else {
                Toast.makeText(requireActivity(), getString(R.string.tasks_ongoing), Toast.LENGTH_SHORT).show()
            }
            filesDialog.dismiss()
        } //加载
        filesDialog.show()
    }

    private fun parseBundle() {
        val bundle = arguments ?: return
        mSelectControl = bundle.getBoolean(BUNDLE_SELECT_CONTROL, mSelectControl)
    }

    private fun initViews() {
        mSearchViewWrapper.apply {
            setAsynchronousUpdatesListener(object : SearchViewWrapper.SearchAsynchronousUpdatesListener {
                override fun onSearch(searchCount: TextView?, string: String?, caseSensitive: Boolean) {
                    controlsListViewCreator.searchControls(searchCount, string, caseSensitive)
                }
            })

            setShowSearchResultsListener(object : SearchViewWrapper.ShowSearchResultsListener {
                override fun onSearch(show: Boolean) {
                    controlsListViewCreator.setShowSearchResultsOnly(show)
                }
            })
        }

        binding.operateView.apply {
            addFileButton.setContentDescription(getString(R.string.controls_import_control))
            addFileButton.setImageResource(R.drawable.z3_ic_import)
            createFolderButton.setContentDescription(getString(R.string.controls_create_new))

            pasteButton.setVisibility(if (PasteFile.getInstance().pasteType != null) View.VISIBLE else View.GONE)

            ZHTools.setTooltipText(
                returnButton,
                addFileButton,
                createFolderButton,
                pasteButton,
                searchButton,
                refreshButton
            )
        }
    }

    private fun startNewbieGuide() {
        if (NewbieGuideUtils.showOnlyOne(TAG)) return
        binding.operateView.apply {
            val fragmentActivity = requireActivity()
            TapTargetSequence(fragmentActivity)
                .targets(
                    NewbieGuideUtils.getSimpleTarget(fragmentActivity, refreshButton, getString(R.string.generic_refresh), getString(R.string.newbie_guide_general_refresh)),
                    NewbieGuideUtils.getSimpleTarget(fragmentActivity, searchButton, getString(R.string.generic_search), getString(R.string.newbie_guide_control_search)),
                    NewbieGuideUtils.getSimpleTarget(fragmentActivity, addFileButton, getString(R.string.controls_import_control), getString(R.string.newbie_guide_control_import)),
                    NewbieGuideUtils.getSimpleTarget(fragmentActivity, createFolderButton, getString(R.string.controls_create_new), getString(R.string.newbie_guide_control_create)),
                    NewbieGuideUtils.getSimpleTarget(fragmentActivity, returnButton, getString(R.string.generic_return), getString(R.string.newbie_guide_general_close)))
                .start()
        }
    }

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.controlLayout, Animations.BounceInDown))
            .apply(AnimPlayer.Entry(binding.operateLayout, Animations.BounceInLeft))
    }

    override fun slideOut(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.controlLayout, Animations.FadeOutUp))
            .apply(AnimPlayer.Entry(binding.operateLayout, Animations.FadeOutRight))
    }
}

