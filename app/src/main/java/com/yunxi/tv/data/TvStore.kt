package com.yunxi.tv.data

import android.content.Context
import com.yunxi.tv.model.ChannelItem
import com.yunxi.tv.model.ChannelKind
import com.yunxi.tv.model.SectionKind
import com.yunxi.tv.model.TvSection
import com.yunxi.tv.model.WebPrefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Local-only storage. The whole library is a small JSON document kept inside the
 * app's private files directory, so channels, partitions and settings survive restarts.
 */
class TvStore(private val context: Context) {
    val sections = mutableListOf<TvSection>()
    var lastSectionId: String? = null
    /** PlayItem.key of the most recently started channel/video. */
    var lastPlayedKey: String? = null

    /** 0 = auto, otherwise the preferred maximum vertical resolution. */
    var resolutionHeight: Int = 0
    var aspectRatio: String = "fit"
    var allowWebTouch: Boolean = false
    var autoReconnect: Boolean = true
    var language: String = "zh-CN"
    var themeId: String = "default"

    private val storeFile = File(context.filesDir, "yunxi_store.json")

    fun load() {
        sections.clear()
        lastSectionId = null
        lastPlayedKey = null
        resolutionHeight = 0
        aspectRatio = "fit"
        allowWebTouch = false
        autoReconnect = true
        language = "zh-CN"
        themeId = "default"
        if (!storeFile.exists()) return
        try {
            val root = JSONObject(storeFile.readText(Charsets.UTF_8))
            lastSectionId = root.optString("lastSectionId").takeIf { it.isNotBlank() }
            lastPlayedKey = root.optString("lastPlayedKey").takeIf { it.isNotBlank() }
            val settings = root.optJSONObject("settings")
            if (settings != null) {
                resolutionHeight = settings.optInt("resolutionHeight", 0)
                aspectRatio = settings.optString("aspectRatio", "fit")
                allowWebTouch = settings.optBoolean("allowWebTouch", false)
                autoReconnect = settings.optBoolean("autoReconnect", true)
                language = settings.optString("language", "zh-CN").ifBlank { "zh-CN" }
                themeId = settings.optString("themeId", "default").ifBlank { "default" }
            }
            val array = root.optJSONArray("sections") ?: JSONArray()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isEmpty()) continue
                val kind = runCatching {
                    SectionKind.valueOf(o.optString("kind", SectionKind.CHANNELS.name).uppercase(Locale.US))
                }.getOrDefault(SectionKind.CHANNELS)
                val section = TvSection(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    name = name,
                    kind = kind,
                    folder = o.optString("folder", "")
                )
                val items = o.optJSONArray("items") ?: JSONArray()
                for (j in 0 until items.length()) {
                    val io = items.optJSONObject(j) ?: continue
                    val url = io.optString("url", "").trim()
                    val itemName = io.optString("name", "").trim()
                    if (url.isEmpty() || itemName.isEmpty()) continue
                    val itemKind = runCatching {
                        ChannelKind.valueOf(io.optString("kind", ChannelKind.LIVE.name).uppercase(Locale.US))
                    }.getOrDefault(ChannelKind.LIVE)
                    val web = io.optJSONObject("web")
                    section.items.add(
                        ChannelItem(
                            id = io.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            name = itemName,
                            kind = itemKind,
                            url = url,
                            web = WebPrefs(
                                desktopMode = web?.optBoolean("desktopMode", false) ?: false,
                                autoFullscreen = web?.optBoolean("autoFullscreen", false) ?: false
                            )
                        )
                    )
                }
                sections.add(section)
            }
            if (lastSectionId != null && sectionById(lastSectionId!!) == null) lastSectionId = null
            if (sections.isEmpty()) lastPlayedKey = null
        } catch (t: Throwable) {
            // Never let a corrupt library prevent the app from opening. Keep a copy
            // of the unreadable file for diagnostics and start with an empty library.
            runCatching {
                val backup = File(context.filesDir, "yunxi_store_corrupt_${System.currentTimeMillis()}.json")
                storeFile.copyTo(backup, overwrite = true)
            }
            sections.clear()
            lastSectionId = null
            lastPlayedKey = null
        }
    }

    @Synchronized
    fun save() {
        try {
            val root = JSONObject()
            root.put("version", 1)
            root.put("lastSectionId", lastSectionId ?: JSONObject.NULL)
            root.put("lastPlayedKey", lastPlayedKey ?: JSONObject.NULL)
            root.put("settings", JSONObject().apply {
                put("resolutionHeight", resolutionHeight)
                put("aspectRatio", aspectRatio)
                put("allowWebTouch", allowWebTouch)
                put("autoReconnect", autoReconnect)
                put("language", language)
                put("themeId", themeId)
            })
            val array = JSONArray()
            for (section in sections) {
                val so = JSONObject()
                so.put("id", section.id)
                so.put("name", section.name)
                so.put("kind", section.kind.name)
                so.put("folder", section.folder)
                val items = JSONArray()
                for (item in section.items) {
                    val io = JSONObject()
                    io.put("id", item.id)
                    io.put("name", item.name)
                    io.put("kind", item.kind.name)
                    io.put("url", item.url)
                    io.put("web", JSONObject().apply {
                        put("desktopMode", item.web.desktopMode)
                        put("autoFullscreen", item.web.autoFullscreen)
                    })
                    items.put(io)
                }
                so.put("items", items)
                array.put(so)
            }
            root.put("sections", array)
            val tmp = File(storeFile.parentFile, storeFile.name + ".tmp")
            tmp.writeText(root.toString(2), Charsets.UTF_8)
            if (!tmp.renameTo(storeFile)) {
                storeFile.delete()
                if (!tmp.renameTo(storeFile)) {
                    storeFile.writeText(root.toString(2), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        } catch (t: Throwable) {
            android.util.Log.e("YunxiStore", "Unable to save library", t)
        }
    }

    fun sectionById(id: String?): TvSection? = sections.firstOrNull { it.id == id }

    fun findSectionByName(name: String): TvSection? {
        val clean = name.trim()
        return sections.firstOrNull { it.name.equals(clean, ignoreCase = true) }
    }

    fun findChannelSectionByName(name: String): TvSection? {
        val clean = name.trim()
        return sections.firstOrNull {
            it.kind == SectionKind.CHANNELS && it.name.equals(clean, ignoreCase = true)
        }
    }

    fun addNamedSection(name: String, kind: SectionKind = SectionKind.CHANNELS, folder: String = ""): TvSection {
        val section = TvSection(name = name.trim(), kind = kind, folder = folder.trim())
        sections.add(section)
        return section
    }

    fun removeSection(id: String): Boolean {
        val index = sections.indexOfFirst { it.id == id }
        if (index < 0) return false
        sections.removeAt(index)
        if (lastSectionId == id) {
            lastSectionId = null
            lastPlayedKey = null
        } else if (lastPlayedKey?.startsWith("local:$id:") == true) {
            lastPlayedKey = null
        }
        return true
    }

    fun moveSection(id: String, delta: Int): Boolean {
        val index = sections.indexOfFirst { it.id == id }
        if (index < 0) return false
        val target = index + delta
        if (target !in sections.indices) return false
        val removed = sections.removeAt(index)
        sections.add(target, removed)
        return true
    }

    fun removeItem(sectionId: String, itemId: String): Boolean {
        val section = sectionById(sectionId) ?: return false
        val removed = section.items.removeAll { it.id == itemId }
        if (removed && lastPlayedKey == "item:$itemId") lastPlayedKey = null
        return removed
    }

    fun moveItem(sectionId: String, itemId: String, delta: Int): Boolean {
        val section = sectionById(sectionId) ?: return false
        val index = section.items.indexOfFirst { it.id == itemId }
        if (index < 0) return false
        val target = index + delta
        if (target !in section.items.indices) return false
        val removed = section.items.removeAt(index)
        section.items.add(target, removed)
        return true
    }

    fun clearAll() {
        sections.clear()
        lastSectionId = null
        lastPlayedKey = null
        save()
    }

    fun totalItems(): Int = sections.sumOf { it.items.size }
}
