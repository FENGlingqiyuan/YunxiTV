package com.yunxi.tv.ui

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yunxi.tv.R
import com.yunxi.tv.data.TvStore
import com.yunxi.tv.databinding.DialogSpeedTestBinding
import com.yunxi.tv.databinding.RowSpeedTestBinding
import com.yunxi.tv.model.ChannelKind
import com.yunxi.tv.model.PlayItem
import com.yunxi.tv.model.PlayKind
import com.yunxi.tv.model.SectionKind
import com.yunxi.tv.theme.AppThemeManager
import com.yunxi.tv.util.NetworkTester
import com.yunxi.tv.util.SpeedTestResult
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

object SpeedTestCache {
    val results = ConcurrentHashMap<String, SpeedTestResult>()

    fun keyOf(item: PlayItem): String = "${item.key}|${item.kind}|${item.url}"
}

class SpeedTestDialog(
    private val activity: Activity,
    store: TvStore,
    private val currentItem: PlayItem?
) {
    private val binding = DialogSpeedTestBinding.inflate(LayoutInflater.from(activity))
    private val dialog: Dialog = Dialogs.createFilled(activity, binding.root, 720)
    private val executor = Executors.newFixedThreadPool(4)
    private val adapter: SpeedAdapter
    private val currentKey = currentItem?.key

    init {
        val all = mutableListOf<PlayItem>()
        for (section in store.sections) {
            if (section.kind != SectionKind.CHANNELS) continue
            for (item in section.items) {
                all.add(
                    PlayItem(
                        key = "item:${item.id}",
                        title = item.name,
                        kind = if (item.kind == ChannelKind.LIVE) PlayKind.LIVE else PlayKind.WEB,
                        url = item.url,
                        sectionId = section.id,
                        sectionName = section.name,
                        sourceItemId = item.id,
                        webPrefs = item.web
                    )
                )
            }
        }
        all.sortWith(compareBy<PlayItem> { if (it.key == currentKey) 0 else 1 })
        adapter = SpeedAdapter(all, currentKey, ::runTest)
        binding.speedList.layoutManager = LinearLayoutManager(activity)
        binding.speedList.adapter = adapter
        binding.speedList.itemAnimator = null
        val empty = all.isEmpty()
        binding.tvSpeedEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        binding.speedList.visibility = if (empty) View.GONE else View.VISIBLE
        binding.btnSpeedCurrent.alpha = if (empty) 0.42f else 1f
        binding.btnSpeedAll.alpha = if (empty) 0.42f else 1f
        binding.btnSpeedAll.isEnabled = !empty
        binding.btnSpeedCurrent.isEnabled = !empty
        binding.btnSpeedClose.setOnClickListener { dialog.dismiss() }
        binding.btnSpeedCurrent.setOnClickListener { testCurrent() }
        binding.btnSpeedAll.setOnClickListener { testAll() }
        dialog.setOnDismissListener {
            executor.shutdownNow()
            adapter.markAllStopped()
        }
        binding.tvSpeedNotice.text =
            "测量到服务器的响应延迟与下载速度。HLS 直播源会先取播放列表，再测其中一个视频分片；测速会短暂消耗少量流量（每个源最多约 4 MB）。"
        updateSummary()
    }

    fun show() {
        dialog.show()
    }

    fun dismiss() {
        if (dialog.isShowing) dialog.dismiss()
    }

    fun isShowing(): Boolean = dialog.isShowing

    private fun testCurrent() {
        val item = currentItem
        if (item == null || item.kind == PlayKind.LOCAL) {
            UiKit.toast(activity, "当前是本地视频或还没有选中频道，无需测速")
            return
        }
        if (adapter.indexOfKey(item.key) < 0) {
            UiKit.toast(activity, "当前频道尚未保存到分区，请先保存后再测速")
            return
        }
        runTest(item)
    }

    private fun testAll() {
        if (adapter.itemCount == 0) return
        val snapshot = adapter.snapshot()
        for (item in snapshot) runTest(item)
    }

    private fun runTest(item: PlayItem) {
        if (!dialog.isShowing) return
        val cacheKey = SpeedTestCache.keyOf(item)
        if (!adapter.markRunning(cacheKey)) return
        updateSummary()
        try {
            executor.execute {
                val result = NetworkTester.test(
                    item.url,
                    web = item.kind == PlayKind.WEB,
                    shouldStop = { Thread.currentThread().isInterrupted }
                )
                SpeedTestCache.results[cacheKey] = result
                activity.runOnUiThread {
                    adapter.markFinished(cacheKey, result)
                    if (dialog.isShowing) updateSummary()
                }
            }
        } catch (e: RejectedExecutionException) {
            adapter.markStopped(cacheKey)
        }
    }

    private fun updateSummary() {
        val total = adapter.itemCount
        val finished = adapter.finishedCount()
        val running = adapter.runningCount()
        val ok = adapter.okCount()
        binding.tvSpeedSummary.text = when {
            total == 0 -> "暂无可测速的直播源或网页"
            running > 0 -> "共 $total 个源 · 测速中 $running · 完成 $finished"
            finished > 0 -> "共 $total 个 · 完成 $finished · 可访问 $ok"
            else -> "共 $total 个可测源"
        }
        binding.btnSpeedCurrent.alpha = if (total == 0) 0.42f else 1f
    }
}

private class SpeedAdapter(
    private val items: List<PlayItem>,
    private val currentKey: String?,
    private val onTest: (PlayItem) -> Unit
) : RecyclerView.Adapter<SpeedAdapter.VH>() {
    private val results = mutableMapOf<String, SpeedTestResult>()
    private val running = mutableSetOf<String>()
    private val stopped = mutableSetOf<String>()

    init {
        for (item in items) {
            val key = SpeedTestCache.keyOf(item)
            SpeedTestCache.results[key]?.let { results[key] = it }
        }
    }

    class VH(val b: RowSpeedTestBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(RowSpeedTestBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    fun snapshot(): List<PlayItem> = items.toList()
    fun indexOfKey(key: String): Int = items.indexOfFirst { it.key == key }
    fun finishedCount(): Int = items.count { SpeedTestCache.keyOf(it) in results }
    fun okCount(): Int = items.count { SpeedTestCache.keyOf(it).let { k -> results[k]?.ok == true } }
    fun runningCount(): Int = running.size

    fun markRunning(cacheKey: String): Boolean {
        if (cacheKey in running) return false
        running.add(cacheKey)
        stopped.remove(cacheKey)
        notifyKey(cacheKey)
        return true
    }

    fun markFinished(cacheKey: String, result: SpeedTestResult) {
        running.remove(cacheKey)
        results[cacheKey] = result
        notifyKey(cacheKey)
    }

    fun markStopped(cacheKey: String) {
        running.remove(cacheKey)
        stopped.add(cacheKey)
        notifyKey(cacheKey)
    }

    fun markAllStopped() {
        running.clear()
        notifyDataSetChanged()
    }

    private fun notifyKey(cacheKey: String) {
        val index = items.indexOfFirst { SpeedTestCache.keyOf(it) == cacheKey }
        if (index >= 0) notifyItemChanged(index)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val b = holder.b
        val ctx = b.root.context
        val cacheKey = SpeedTestCache.keyOf(item)
        val result = results[cacheKey]
        val isRunning = cacheKey in running
        val isCurrent = item.key == currentKey
        val accent = AppThemeManager.accent(ctx)
        val danger = UiKit.color(ctx, R.color.danger)
        val warning = UiKit.color(ctx, R.color.warning)
        val secondary = UiKit.color(ctx, R.color.text_secondary)
        val muted = UiKit.color(ctx, R.color.text_muted)

        b.root.background = UiKit.roundedBg(
            color = if (isCurrent) AppThemeManager.accentContainer(ctx) else AppThemeManager.cardSoft(ctx),
            radiusDp = if (AppThemeManager.isMc()) 0f else 16f,
            strokeColor = if (isCurrent) UiKit.alpha(accent, 0.55f) else Color.TRANSPARENT,
            strokeDp = if (isCurrent) 1f else 0f
        )
        if (item.kind == PlayKind.WEB) {
            b.speedBadgeFrame.setBackgroundResource(R.drawable.bg_badge_web)
            b.ivSpeedKind.setImageResource(R.drawable.ic_globe)
            b.ivSpeedKind.imageTintList = ColorStateList.valueOf(UiKit.color(ctx, R.color.blue))
        } else {
            b.speedBadgeFrame.setBackgroundResource(R.drawable.bg_badge_live)
            b.ivSpeedKind.setImageResource(R.drawable.ic_tv)
            b.ivSpeedKind.imageTintList = ColorStateList.valueOf(danger)
        }
        b.tvSpeedName.text = item.title
        b.tvSpeedUrl.text = item.url
        b.tvSpeedUrl.setTextColor(muted)
        b.tvSpeedResult.text = when {
            isRunning -> "正在测速，请稍候…"
            result == null -> if (cacheKey in stopped) "已取消测速，点击右侧按钮可以重试" else "尚未测试 · 点击右侧“测速”开始"
            !result.ok -> "测速失败：${result.summary}" + if (result.detail.isNotBlank()) "\n${result.detail}" else ""
            result.detail.isNotBlank() -> "${result.summary}\n${result.detail}"
            else -> result.summary
        }
        b.tvSpeedResult.setTextColor(
            when {
                isRunning -> accent
                result == null -> secondary
                !result.ok -> danger
                result.quality >= 3 -> accent
                result.quality == 2 -> warning
                else -> Color.parseColor("#FFA36C")
            }
        )
        b.speedProgress.visibility = if (isRunning) View.VISIBLE else View.GONE
        b.btnSpeedTest.text = when {
            isRunning -> "测试中"
            result != null -> "重测"
            else -> "测速"
        }
        b.btnSpeedTest.isEnabled = !isRunning
        b.btnSpeedTest.alpha = if (isRunning) 0.55f else 1f
        b.btnSpeedTest.setOnClickListener {
            if (!isRunning) onTest(item)
        }
    }
}
