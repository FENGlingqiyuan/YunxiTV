package com.yunxi.tv.ui

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.yunxi.tv.R
import com.yunxi.tv.data.TvStore
import com.yunxi.tv.databinding.DialogNameBinding
import com.yunxi.tv.databinding.DialogSourceEditorBinding
import com.yunxi.tv.databinding.DialogVideoSectionBinding
import com.yunxi.tv.databinding.DialogWebSettingsBinding
import com.yunxi.tv.model.ChannelItem
import com.yunxi.tv.model.ChannelKind
import com.yunxi.tv.model.SectionKind
import com.yunxi.tv.model.TvSection
import com.yunxi.tv.theme.AppThemeManager
import com.yunxi.tv.util.SourceParser

fun storageAccessNeeded(activity: Activity): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        !Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
    }
}

fun showNameDialog(
    activity: Activity,
    eyeline: String,
    title: String,
    subtitle: String,
    initial: String,
    confirmText: String,
    existingNames: Set<String>,
    ignoreName: String? = null,
    onConfirm: (String) -> Unit
) {
    val b = DialogNameBinding.inflate(LayoutInflater.from(activity))
    b.tvNameEyeline.text = eyeline
    b.tvNameTitle.text = title
    b.tvNameSub.text = subtitle
    b.etName.setText(initial)
    b.etName.setSelection(b.etName.text?.length ?: 0)
    b.btnNameConfirm.text = confirmText
    val dialog = Dialogs.createWrapped(activity, b.root, 430)
    b.btnNameClose.setOnClickListener { dialog.dismiss() }
    b.btnNameCancel.setOnClickListener { dialog.dismiss() }
    fun submit() {
        val name = b.etName.text?.toString()?.trim().orEmpty()
        val error = when {
            name.isEmpty() -> "请填写分区名称"
            name.length > 40 -> "分区名称不能超过 40 个字"
            existingNames.any { it.equals(name, ignoreCase = true) && !it.equals(ignoreName, ignoreCase = true) } ->
                "已经有同名分区了，请换一个名字"
            else -> null
        }
        if (error != null) {
            b.tvNameError.text = error
            b.tvNameError.visibility = View.VISIBLE
            return
        }
        b.tvNameError.visibility = View.GONE
        dialog.dismiss()
        onConfirm(name)
    }
    b.btnNameConfirm.setOnClickListener { submit() }
    b.etName.setOnEditorActionListener { _, actionId, _ ->
        if (actionId == EditorInfo.IME_ACTION_DONE) {
            submit()
            true
        } else {
            false
        }
    }
    dialog.show()
    b.etName.requestFocus()
}

/**
 * Editor for adding live sources, adding webpages, or editing one existing entry.
 * It validates every line before writing anything, so a typo never silently drops
 * a channel.
 */
class SourceEditorDialog(
    private val activity: Activity,
    private val store: TvStore,
    /** WEB/LIVE for the legacy single-kind editor; null for the unified add editor. */
    private val kind: ChannelKind?,
    initialSection: String?,
    initialContent: String = "",
    private val editing: ChannelItem? = null,
    private val onPickM3u: (SourceEditorDialog) -> Unit = {},
    private val onAdded: (section: TvSection, added: List<ChannelItem>, createdSection: Boolean) -> Unit,
    private val onEdited: (ChannelItem) -> Unit = {}
) {
    val b = DialogSourceEditorBinding.inflate(LayoutInflater.from(activity))
    val dialog: Dialog = Dialogs.createFilled(activity, b.root, 660)
    private val isEditing = editing != null
    private val chips = mutableListOf<Pair<TextView, String>>()
    private val isWeb = kind == ChannelKind.WEB
    private val isMixed = kind == null

    init {
        if (isEditing) {
            b.tvEditorEyeline.text = "管理内容  /  ${if (isWeb) "网页" else "直播源"}"
            b.tvEditorTitle.text = if (isWeb) "编辑网页" else "编辑直播源"
            b.tvEditorIntro.text = "修改频道名称或链接。若修改了当前正在播放的条目，保存后会立即重新加载。"
            b.tvSectionLabel.visibility = View.GONE
            b.etSection.visibility = View.GONE
            b.sectionChipsScroll.visibility = View.GONE
            b.tvContentLabel.text = "频道内容  /  仅一行"
            b.tvEditorFormat.text = if (isWeb) "频道名 网页地址；只保留一条" else "频道名 直播源链接；只保留一条"
            b.etContent.setText("${editing!!.name} ${editing!!.url}")
            b.etContent.hint = if (isWeb) "新闻网页 https://example.com/news" else "辽宁卫视 https://example.com/live.m3u8"
            b.btnEditorFile.visibility = View.GONE
            b.btnEditorSave.text = "保存修改"
        } else {
            b.tvEditorEyeline.text = "添加内容  /  ${if (isWeb) "网页" else "直播源"}"
            b.tvEditorTitle.text = if (isWeb) "添加网页" else "添加直播源"
            b.tvEditorIntro.text = if (isWeb) {
                "填写分区名，再按“频道名 网页地址”粘贴，每行一个。网页会与直播源一起出现在分区里。"
            } else {
                "填写分区名，再按“频道名 直播源链接”粘贴，每行一个频道。保存后会自动保存在本机。"
            }
            b.tvEditorFormat.text = if (isWeb) {
                "每行：频道名 网页地址（空格或 | 分隔；仅支持 HTTP / HTTPS）"
            } else {
                "每行：频道名 直播源链接（空格或 | 分隔；也支持粘贴 M3U 内容）"
            }
            b.etContent.hint = if (isWeb) {
                "新闻网页 https://example.com/news\n少儿网页 https://example.com/kids"
            } else {
                "辽宁卫视 https://example.com/live.m3u8\n美国新闻 https://example.com/news.m3u8"
            }
            b.etSection.setText(initialSection.orEmpty())
            b.etSection.setSelection(b.etSection.text?.length ?: 0)
            b.etContent.setText(initialContent)
            b.btnEditorFile.visibility = if (isWeb) View.GONE else View.VISIBLE
            b.btnEditorSave.text = "保存并播放"
            setupSectionChips()
        }
        if (isMixed) {
            b.tvEditorEyeline.text = "添加内容  /  自动识别"
            b.tvEditorTitle.text = "添加直播源 / 网页"
            b.tvEditorIntro.text = "填写分区名，粘贴或读取 TXT：每行“频道名 链接”。会按链接自动识别为直播源或网页，保存后存放在本机。"
            b.tvEditorFormat.text = "自动识别：.m3u8/.m3u/.flv/.ts/.mpd 等媒体后缀或 RTSP/RTMP 作直播源；其他 HTTP/HTTPS 作网页；也支持 M3U 内容"
            b.etContent.hint = "CCTV1综合 https://example.com/live.m3u8\n新闻网页 https://example.com/news"
            b.btnEditorFile.text = "读取 TXT / M3U 文件"
            b.etContent.contentDescription = "直播源和网页列表，每行一个频道名和链接"
        }
        b.btnEditorClose.setOnClickListener { dialog.dismiss() }
        b.btnEditorCancel.setOnClickListener { dialog.dismiss() }
        b.btnEditorSave.setOnClickListener { attemptSave() }
        b.btnEditorFile.setOnClickListener {
            if (!isEditing && !isWeb) onPickM3u(this)
        }
    }

    private fun setupSectionChips() {
        val sections = store.sections.filter { it.kind == SectionKind.CHANNELS }
        if (sections.isEmpty()) {
            b.sectionChipsScroll.visibility = View.GONE
            return
        }
        b.sectionChipsScroll.visibility = View.VISIBLE
        b.sectionChips.removeAllViews()
        chips.clear()
        for (section in sections) {
            val chip = UiKit.chip(
                activity, section.name, false, heightDp = 28f,
                horizontalPaddingDp = 10f, textSizeSp = 11f
            )
            val lp = chip.layoutParams as LinearLayout.LayoutParams
            lp.setMargins(0, 0, UiKit.dp(activity, 6), 0)
            chip.layoutParams = lp
            chip.setOnClickListener {
                b.etSection.setText(section.name)
                b.etSection.setSelection(b.etSection.text?.length ?: 0)
            }
            b.sectionChips.addView(chip)
            chips.add(chip to section.name)
        }
        b.etSection.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = updateChipSelection()
        })
        updateChipSelection()
    }

    private fun updateChipSelection() {
        val name = b.etSection.text?.toString()?.trim().orEmpty()
        for ((chip, chipName) in chips) {
            UiKit.styleChip(activity, chip, chipName.equals(name, ignoreCase = true))
        }
    }

    fun show() {
        dialog.show()
    }

    fun isShowing(): Boolean = dialog.isShowing

    fun applyLoadedM3u(text: String) {
        b.etContent.setText(text)
        b.etContent.setSelection(b.etContent.text?.length ?: 0)
        if (!isEditing && b.etSection.text.isNullOrBlank()) {
            val group = SourceParser.inferGroupTitle(text)
            if (!group.isNullOrBlank()) {
                b.etSection.setText(group.take(40))
                b.etSection.setSelection(b.etSection.text?.length ?: 0)
            }
        }
        b.tvEditorError.visibility = View.GONE
    }

    private fun showError(message: String, focusSection: Boolean = false, focusContent: Boolean = false) {
        b.tvEditorError.text = message
        b.tvEditorError.visibility = View.VISIBLE
        if (focusSection) b.etSection.requestFocus()
        if (focusContent) b.etContent.requestFocus()
    }

    private fun parse(content: String): com.yunxi.tv.util.SourceParseResult =
        if (isWeb) SourceParser.parseWeb(content) else SourceParser.parseLive(content)

    private fun attemptSave() {
        val content = b.etContent.text?.toString().orEmpty()
        if (editing != null) {
            if (content.isBlank()) {
                showError("还没有填写频道内容", focusContent = true)
                return
            }
            val parsed = parse(content)
            if (parsed.errors.isNotEmpty() || parsed.items.size != 1) {
                val detail = parsed.errors.take(3).joinToString("\n")
                showError(
                    buildString {
                        append("编辑时请保留且只保留一行“频道名 链接”。")
                        if (detail.isNotBlank()) append("\n").append(detail)
                    },
                    focusContent = true
                )
                return
            }
            val source = parsed.items[0]
            editing.name = source.name
            editing.url = source.url
            store.save()
            dialog.dismiss()
            onEdited(editing)
            return
        }

        val sectionName = b.etSection.text?.toString()?.trim().orEmpty()
        if (sectionName.isEmpty()) {
            showError("请先填写分区名称，例如“辽宁频道”或“美国频道”。", focusSection = true)
            return
        }
        if (sectionName.length > 40) {
            showError("分区名称不能超过 40 个字。", focusSection = true)
            return
        }
        if (content.isBlank()) {
            showError(
                when {
                    isMixed -> "还没有填写直播源或网页。请按“频道名 链接”每行一条粘贴，或点上方“读取 TXT / M3U 文件”。"
                    isWeb -> "还没有填写网页内容。请按“频道名 网页地址”每行一条粘贴。"
                    else -> "还没有填写直播源内容。请按“频道名 直播源链接”每行一条粘贴。"
                },
                focusContent = true
            )
            return
        }
        val parsedSingle = if (isMixed) null else parse(content)
        val parsedMixed = if (isMixed) SourceParser.parseMixed(content) else null
        val errors = parsedMixed?.errors ?: parsedSingle?.errors ?: emptyList()
        if (errors.isNotEmpty()) {
            val more = if (errors.size > 3) "\n…共 ${errors.size} 行需要修改" else ""
            showError(
                "有 ${errors.size} 行无法识别，请修改后再保存（本次未添加任何内容）：\n" +
                    errors.take(3).joinToString("\n") + more,
                focusContent = true
            )
            return
        }
        val parsedCount = parsedMixed?.items?.size ?: parsedSingle?.items?.size ?: 0
        if (parsedCount == 0) {
            showError("没有找到可添加的内容，请检查输入格式。", focusContent = true)
            return
        }
        val existingChannel = store.findChannelSectionByName(sectionName)
        val sameName = store.findSectionByName(sectionName)
        if (existingChannel == null && sameName != null) {
            showError("“$sectionName”已经是视频分区了，请换一个名称；直播源、网页和视频不能放在同一个分区里。", focusSection = true)
            return
        }
        val created = existingChannel == null
        val section = existingChannel ?: store.addNamedSection(sectionName, SectionKind.CHANNELS)
        val added = if (parsedMixed != null) {
            parsedMixed.items.map { source ->
                ChannelItem(name = source.name, kind = source.kind, url = source.url)
            }
        } else {
            val singleKind = kind ?: ChannelKind.LIVE
            parsedSingle!!.items.map { source ->
                ChannelItem(name = source.name, kind = singleKind, url = source.url)
            }
        }
        section.items.addAll(added)
        store.lastSectionId = section.id
        store.save()
        dialog.dismiss()
        onAdded(section, added, created)
    }
}

class VideoSectionDialog(
    private val activity: Activity,
    private val store: TvStore,
    private val onPickFolder: (VideoSectionDialog) -> Unit,
    private val onRequestStorage: () -> Unit,
    private val onSaved: (List<TvSection>) -> Unit
) {
    val b = DialogVideoSectionBinding.inflate(LayoutInflater.from(activity))
    val dialog: Dialog = Dialogs.createFilled(activity, b.root, 660)

    init {
        b.btnVideoClose.setOnClickListener { dialog.dismiss() }
        b.btnVideoCancel.setOnClickListener { dialog.dismiss() }
        b.btnVideoPick.setOnClickListener { onPickFolder(this) }
        b.btnVideoStorage.setOnClickListener { onRequestStorage() }
        b.btnVideoSave.setOnClickListener { attemptSave() }
        refreshStorageButton()
    }

    fun show() {
        dialog.show()
    }

    fun isShowing(): Boolean = dialog.isShowing

    fun refreshStorageButton() {
        b.btnVideoStorage.visibility = if (storageAccessNeeded(activity)) View.VISIBLE else View.GONE
    }

    fun applyPickedFolder(uri: Uri) {
        val current = b.etVideoSections.text?.toString().orEmpty().trimEnd()
        var index = 1
        var name = "视频分区$index"
        while (store.findSectionByName(name) != null) {
            index++
            name = "视频分区$index"
        }
        val line = "$name ${uri}"
        val newText = if (current.isBlank()) line else "$current\n$line"
        b.etVideoSections.setText(newText)
        b.etVideoSections.setSelection(newText.length)
        b.tvVideoError.visibility = View.GONE
    }

    private fun showError(message: String) {
        b.tvVideoError.text = message
        b.tvVideoError.visibility = View.VISIBLE
    }

    private fun attemptSave() {
        val text = b.etVideoSections.text?.toString().orEmpty()
        if (text.isBlank()) {
            showError("请按“分区名 文件夹路径”填写至少一行；也可以点击“选择文件夹并填入”。")
            return
        }
        val parsed = SourceParser.parseVideoFolders(text)
        if (parsed.errors.isNotEmpty()) {
            val more = if (parsed.errors.size > 3) "\n…共 ${parsed.errors.size} 行需要修改" else ""
            showError("有 ${parsed.errors.size} 行无法识别，请修改后再保存：\n" + parsed.errors.take(3).joinToString("\n") + more)
            return
        }
        if (parsed.entries.isEmpty()) {
            showError("没有找到可添加的视频分区，请检查输入格式。")
            return
        }
        val badNames = parsed.entries.mapNotNull { entry ->
            val existing = store.findSectionByName(entry.name)
            if (existing != null && existing.kind != SectionKind.VIDEO_FOLDER) entry.name else null
        }
        if (badNames.isNotEmpty()) {
            showError("这些名字已经被频道分区使用，请换一个名称：${badNames.joinToString("、")}")
            return
        }
        val touched = mutableListOf<TvSection>()
        for (entry in parsed.entries) {
            val existing = store.findSectionByName(entry.name)
            if (existing != null && existing.kind == SectionKind.VIDEO_FOLDER) {
                existing.folder = entry.folder
                touched.add(existing)
            } else {
                val section = store.addNamedSection(entry.name, SectionKind.VIDEO_FOLDER, entry.folder)
                touched.add(section)
            }
        }
        store.save()
        dialog.dismiss()
        onSaved(touched)
    }
}

class WebSettingsDialog(
    private val activity: Activity,
    private val store: TvStore,
    private val item: ChannelItem,
    private val onSaved: (item: ChannelItem, modeChanged: Boolean) -> Unit
) {
    private val b = DialogWebSettingsBinding.inflate(LayoutInflater.from(activity))
    private val dialog: Dialog = Dialogs.createWrapped(activity, b.root, 650)
    private var desktopMode = item.web.desktopMode
    private var autoFullscreen = item.web.autoFullscreen
    private var nativePlayer = item.web.nativePlayer

    init {
        b.tvWebSettingsTitle.text = item.name
        b.tvWebSettingsSub.text = item.url
        b.switchWebAutoFullscreen.isChecked = autoFullscreen
        b.switchWebNativePlayer.isChecked = nativePlayer
        updateOptions()
        b.layoutWebMobile.setOnClickListener {
            desktopMode = false
            updateOptions()
        }
        b.layoutWebDesktop.setOnClickListener {
            desktopMode = true
            updateOptions()
        }
        b.btnWebSettingsClose.setOnClickListener { dialog.dismiss() }
        b.btnWebSettingsCancel.setOnClickListener { dialog.dismiss() }
        b.btnWebSettingsSave.setOnClickListener { save() }
    }

    private fun updateOptions() {
        val accent = AppThemeManager.accent(activity)
        val primary = UiKit.color(activity, R.color.text_primary)
        val secondary = UiKit.color(activity, R.color.text_secondary)
        b.layoutWebMobile.setBackgroundResource(if (!desktopMode) R.drawable.bg_option_selected else R.drawable.bg_option_normal)
        b.layoutWebDesktop.setBackgroundResource(if (desktopMode) R.drawable.bg_option_selected else R.drawable.bg_option_normal)
        b.optMobileDot.setBackgroundResource(if (!desktopMode) R.drawable.bg_radio_selected else R.drawable.bg_radio_normal)
        b.optDesktopDot.setBackgroundResource(if (desktopMode) R.drawable.bg_radio_selected else R.drawable.bg_radio_normal)
        b.tvOptMobileTitle.setTextColor(if (!desktopMode) primary else secondary)
        b.tvOptDesktopTitle.setTextColor(if (desktopMode) primary else secondary)
        b.tvOptMobileTitle.setTextColor(if (!desktopMode) accent else secondary)
        b.tvOptDesktopTitle.setTextColor(if (desktopMode) accent else secondary)
    }

    private fun save() {
        autoFullscreen = b.switchWebAutoFullscreen.isChecked
        nativePlayer = b.switchWebNativePlayer.isChecked
        val previous = item.web
        val modeChanged = previous.desktopMode != desktopMode
        if (previous.desktopMode == desktopMode && previous.autoFullscreen == autoFullscreen &&
            previous.nativePlayer == nativePlayer) {
            dialog.dismiss()
            return
        }
        item.web = previous.copy(desktopMode = desktopMode, autoFullscreen = autoFullscreen, nativePlayer = nativePlayer)
        store.save()
        dialog.dismiss()
        onSaved(item, modeChanged)
    }

    fun show() {
        dialog.show()
    }
}
