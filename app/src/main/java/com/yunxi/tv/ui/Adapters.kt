package com.yunxi.tv.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.yunxi.tv.R
import com.yunxi.tv.databinding.RowChannelBinding
import com.yunxi.tv.databinding.RowSectionBinding
import com.yunxi.tv.model.PlayItem
import com.yunxi.tv.model.PlayKind
import com.yunxi.tv.model.SectionKind
import com.yunxi.tv.model.TvSection
import com.yunxi.tv.theme.AppThemeManager
import com.yunxi.tv.util.hostOf
import com.yunxi.tv.util.webBrowsingLabel
import java.util.Locale

class SectionRailAdapter(
    private val onSectionClick: (TvSection) -> Unit
) : RecyclerView.Adapter<SectionRailAdapter.VH>() {
    private var sections: List<TvSection> = emptyList()
    private var metas: Map<String, String> = emptyMap()
    private var selectedId: String? = null

    fun submit(newSections: List<TvSection>, newSelectedId: String?, newMetas: Map<String, String>) {
        sections = newSections
        selectedId = newSelectedId
        metas = newMetas
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(RowSectionBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun getItemCount(): Int = sections.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val section = sections[position]
        val context = holder.b.root.context
        val selected = section.id == selectedId
        val accent = AppThemeManager.accent(context)
        val muted = UiKit.color(context, R.color.text_muted)
        holder.b.root.background = UiKit.roundedBg(
            color = if (selected) AppThemeManager.accentContainer(context) else Color.TRANSPARENT,
            radiusDp = if (AppThemeManager.isMc()) 0f else 13f,
            strokeColor = if (selected) UiKit.alpha(accent, 0.62f) else Color.TRANSPARENT,
            strokeDp = if (selected) 1.2f else 0f
        )
        holder.b.ivSectionIcon.setImageResource(
            if (section.kind == SectionKind.CHANNELS) R.drawable.ic_tv else R.drawable.ic_folder
        )
        holder.b.ivSectionIcon.imageTintList = ColorStateList.valueOf(
            if (selected) accent else if (section.kind == SectionKind.VIDEO_FOLDER) UiKit.color(context, R.color.warning) else muted
        )
        holder.b.tvSectionName.text = section.name
        holder.b.tvSectionName.setTextColor(
            if (selected) UiKit.color(context, R.color.text_primary) else UiKit.color(context, R.color.text_secondary)
        )
        holder.b.tvSectionMeta.text = metas[section.id] ?: if (section.kind == SectionKind.CHANNELS) {
            "${section.items.size} 个频道"
        } else {
            "视频文件夹"
        }
        holder.b.tvSectionMeta.setTextColor(if (selected) accent else muted)
        holder.b.root.setOnClickListener { onSectionClick(section) }
    }

    class VH(val b: RowSectionBinding) : RecyclerView.ViewHolder(b.root)
}

class ChannelAdapter(
    private val onPlay: (Int) -> Unit,
    private val onWebSettings: (PlayItem) -> Unit,
    private val onMore: (PlayItem) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.VH>() {
    private var items: List<PlayItem> = emptyList()
    private var selectedKey: String? = null

    fun submit(newItems: List<PlayItem>, newSelectedKey: String?) {
        items = newItems
        selectedKey = newSelectedKey
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(RowChannelBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val b = holder.b
        val context = b.root.context
        val accent = AppThemeManager.accent(context)
        val selected = item.key == selectedKey
        b.root.background = UiKit.roundedBg(
            color = if (selected) AppThemeManager.accentContainer(context) else Color.TRANSPARENT,
            radiusDp = if (AppThemeManager.isMc()) 0f else 14f,
            strokeColor = if (selected) UiKit.alpha(accent, 0.42f) else Color.TRANSPARENT,
            strokeDp = if (selected) 1f else 0f
        )
        b.tvIndex.text = String.format(Locale.US, "%02d", position + 1)
        b.tvIndex.setTextColor(if (selected) accent else UiKit.color(context, R.color.text_muted))
        b.tvName.text = item.title
        b.tvName.setTextColor(UiKit.color(context, R.color.text_primary))
        b.tvSub.text = when (item.kind) {
            PlayKind.LIVE -> "直播源 · ${hostOf(item.url)}"
            PlayKind.WEB -> buildString {
                append("网页 · ")
                append(webBrowsingLabel(item.webPrefs.desktopMode))
                if (item.webPrefs.autoFullscreen) append(" · 自动全屏")
                if (item.webPrefs.nativePlayer) append(" · 原生优先")
                append(" · ")
                append(hostOf(item.url))
            }
            PlayKind.LOCAL -> {
                val ext = item.title.substringAfterLast('.', "").uppercase(Locale.US)
                if (ext.length in 2..5) "本地视频 · $ext" else "本地视频"
            }
        }
        when (item.kind) {
            PlayKind.LIVE -> {
                b.badgeFrame.setBackgroundResource(R.drawable.bg_badge_live)
                b.ivKind.setImageResource(R.drawable.ic_tv)
                b.ivKind.imageTintList = ColorStateList.valueOf(UiKit.color(context, R.color.danger))
            }
            PlayKind.WEB -> {
                b.badgeFrame.setBackgroundResource(R.drawable.bg_badge_web)
                b.ivKind.setImageResource(R.drawable.ic_globe)
                b.ivKind.imageTintList = ColorStateList.valueOf(UiKit.color(context, R.color.blue))
            }
            PlayKind.LOCAL -> {
                b.badgeFrame.setBackgroundResource(R.drawable.bg_badge_local)
                b.ivKind.setImageResource(R.drawable.ic_movie)
                b.ivKind.imageTintList = ColorStateList.valueOf(UiKit.color(context, R.color.warning))
            }
        }

        val isWeb = item.kind == PlayKind.WEB
        b.btnWebSettings.visibility = if (isWeb) View.VISIBLE else View.GONE
        if (isWeb) {
            b.btnWebSettings.setOnClickListener { onWebSettings(item) }
        } else {
            b.btnWebSettings.setOnClickListener(null)
        }
        val canManage = item.kind != PlayKind.LOCAL
        b.btnMore.visibility = if (canManage) View.VISIBLE else View.GONE
        if (canManage) {
            b.btnMore.setOnClickListener { onMore(item) }
        } else {
            b.btnMore.setOnClickListener(null)
        }
        b.root.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) onPlay(pos)
        }
    }

    class VH(val b: RowChannelBinding) : RecyclerView.ViewHolder(b.root)
}

fun TextView.setChipStyle(selected: Boolean) {
    UiKit.styleChip(context, this, selected)
}
