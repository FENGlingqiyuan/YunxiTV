package com.yunxi.tv.i18n

import android.app.Dialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** The eight UI languages offered on the welcome screen and in settings. */
enum class AppLanguage(val code: String, val nativeName: String) {
    SIMPLIFIED_CHINESE("zh-CN", "简体中文"),
    TRADITIONAL_CHINESE("zh-TW", "繁體中文"),
    ENGLISH("en", "English"),
    JAPANESE("ja", "日本語"),
    KOREAN("ko", "한국어"),
    LATIN("la", "Latina"),
    RUSSIAN("ru", "Русский"),
    GERMAN("de", "Deutsch");

    companion object {
        val all: List<AppLanguage> = entries
        fun fromCode(code: String?): AppLanguage = all.firstOrNull { it.code == code } ?: SIMPLIFIED_CHINESE

        /**
         * Resolve the phone's current locale to one of the eight UI languages.
         * Chinese regions using Traditional characters map to 繁體中文; all
         * unsupported system locales fall back to English.
         */
        fun fromLocale(locale: Locale): AppLanguage {
            return when (locale.language.lowercase(Locale.ROOT)) {
                "zh" -> {
                    val traditional = locale.script.equals("Hant", ignoreCase = true) ||
                        locale.country.uppercase(Locale.ROOT) in setOf("TW", "HK", "MO")
                    if (traditional) TRADITIONAL_CHINESE else SIMPLIFIED_CHINESE
                }
                "en" -> ENGLISH
                "ja" -> JAPANESE
                "ko" -> KOREAN
                "la" -> LATIN
                "ru" -> RUSSIAN
                "de" -> GERMAN
                else -> ENGLISH
            }
        }
    }
}

/**
 * Lightweight runtime localisation. Simplified Chinese is the source language and
 * lives directly in the UI/code. Each other language ships a JSON dictionary in
 * assets/i18n: exact UI phrases plus patterns for sentences composed at runtime.
 *
 * UI text is translated in place, which lets the whole app (including dialogs,
 * toasts, server errors and older programmatic screens) follow the chosen
 * language without depending on the device locale.
 */
object I18n {
    /** Stored language value meaning "follow the phone's system language". */
    const val SYSTEM_CODE = "system"

    private class CompiledPattern(
        val regex: Regex,
        val placeholderOrder: List<Int>,
        val translation: String
    )

    private class Pack(
        val exact: Map<String, String>,
        val patterns: List<CompiledPattern>
    )

    private data class WatchedDialog(val ref: WeakReference<Dialog>, val createdAt: Long)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val cache = ConcurrentHashMap<String, String>()
    private val watchedDialogs = mutableListOf<WatchedDialog>()
    private var dialogTickerScheduled = false

    @Volatile
    var currentCode: String = "zh-CN"
        private set

    /** What the user selected: a concrete language code or [SYSTEM_CODE]. */
    @Volatile
    var currentSelection: String = "zh-CN"
        private set

    @Volatile
    private var currentPack: Pack? = null

    @Volatile
    private var fallbackPack: Pack? = null

    val languages: List<AppLanguage> get() = AppLanguage.all

    fun currentLanguage(): AppLanguage = AppLanguage.fromCode(currentCode)

    fun init(context: Context, code: String) {
        val selection = if (code == SYSTEM_CODE) SYSTEM_CODE else AppLanguage.fromCode(code).code
        val effective = if (selection == SYSTEM_CODE) AppLanguage.fromLocale(Locale.getDefault()).code else selection
        currentSelection = selection
        if (effective == currentCode && (effective == "zh-CN" || currentPack != null)) return
        currentCode = effective
        cache.clear()
        currentPack = if (effective == "zh-CN") null else loadPack(context, effective)
        fallbackPack = if (effective == "en" || effective == "zh-CN" || effective == "zh-TW") null
        else loadPack(context, "en")
    }

    /**
     * When "System default language" is selected, re-read the system locale.
     * Returns true when the effective language changed (caller recreates UI).
     */
    fun refreshSystemLanguageIfNeeded(context: Context): Boolean {
        if (currentSelection != SYSTEM_CODE) return false
        val effective = AppLanguage.fromLocale(Locale.getDefault()).code
        if (effective == currentCode) return false
        init(context, SYSTEM_CODE)
        return true
    }

    val isSystemSelected: Boolean get() = currentSelection == SYSTEM_CODE

    private fun loadPack(context: Context, code: String): Pack? {
        return runCatching {
            val body = context.assets.open("i18n/$code.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(body)
            val exact = HashMap<String, String>()
            root.optJSONObject("exact")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optString(key)
                    if (key.isNotEmpty() && value.isNotEmpty()) exact[key] = value
                }
            }
            val patterns = ArrayList<CompiledPattern>()
            root.optJSONArray("patterns")?.let { array ->
                for (i in 0 until array.length()) {
                    val p = array.optJSONObject(i) ?: continue
                    val zh = p.optString("zh")
                    val tr = p.optString("tr")
                    if (zh.isNotBlank() && tr.isNotBlank()) compilePattern(zh, tr)?.let { patterns.add(it) }
                }
            }
            Pack(exact, patterns)
        }.getOrNull()
    }

    private fun compilePattern(source: String, translation: String): CompiledPattern? {
        val sb = StringBuilder("^")
        val order = ArrayList<Int>()
        var i = 0
        while (i < source.length) {
            if (source[i] == '{') {
                val end = source.indexOf('}', i + 1)
                if (end > i + 1) {
                    val inner = source.substring(i + 1, end)
                    if (inner.isNotEmpty() && inner.all { it.isDigit() }) {
                        order.add(inner.toInt())
                        sb.append("(.+?)")
                        i = end + 1
                        continue
                    }
                }
            }
            val start = i
            i++
            while (i < source.length) {
                if (source[i] == '{') {
                    val end = source.indexOf('}', i + 1)
                    if (end > i + 1 && source.substring(i + 1, end).let { s -> s.isNotEmpty() && s.all { it.isDigit() } }) break
                }
                i++
            }
            sb.append(Regex.escape(source.substring(start, i)))
        }
        sb.append("$")
        return runCatching {
            CompiledPattern(Regex(sb.toString(), setOf(RegexOption.DOT_MATCHES_ALL)), order, translation)
        }.getOrNull()
    }

    private fun applyPattern(pack: Pack, text: String): String? {
        for (p in pack.patterns) {
            val match = p.regex.matchEntire(text) ?: continue
            var result = p.translation
            p.placeholderOrder.forEachIndexed { groupIndex, placeholder ->
                val raw = match.groupValues.getOrNull(groupIndex + 1).orEmpty()
                // Values injected into templates are often small UI labels
                // (for example "直播源"/"网页"). Translate such exact matches
                // too, so a localised sentence does not contain a stray label.
                val value = currentPack?.exact?.get(raw) ?: fallbackPack?.exact?.get(raw) ?: raw
                result = result.replace("{$placeholder}", value)
            }
            return result
        }
        return null
    }

    /** Translate one complete UI string (exact phrase first, then runtime patterns). */
    fun t(text: String?): String {
        if (text.isNullOrEmpty()) return text.orEmpty()
        if (currentCode == "zh-CN") return text
        cache[text]?.let { return it }
        if (text.none { it in '\u4e00'..'\u9fff' }) return text
        val pack = currentPack ?: return text
        pack.exact[text]?.let { cache[text] = it; return it }
        applyPattern(pack, text)?.let { cache[text] = it; return it }
        val fallback = fallbackPack
        if (fallback != null) {
            fallback.exact[text]?.let { cache[text] = it; return it }
            applyPattern(fallback, text)?.let { cache[text] = it; return it }
        }
        return text
    }

    /**
     * Translate all framework TextViews/buttons in a view tree. EditText user
     * content is never touched; only its hint is localised.
     */
    fun localizeTree(root: View?) {
        if (root == null || currentCode == "zh-CN") return
        if (root is TextView) {
            val hint = root.hint
            if (!hint.isNullOrEmpty()) {
                val translated = t(hint.toString())
                if (translated != hint.toString()) root.hint = translated
            }
            if (root !is EditText) {
                val current = root.text
                if (!current.isNullOrEmpty()) {
                    val original = current.toString()
                    val translated = t(original)
                    if (translated != original) root.text = translated
                }
            }
            root.contentDescription?.toString()?.let { desc ->
                val translated = t(desc)
                if (translated != desc) root.contentDescription = translated
            }
        } else {
            root.contentDescription?.toString()?.let { desc ->
                val translated = t(desc)
                if (translated != desc) root.contentDescription = translated
            }
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) localizeTree(root.getChildAt(i))
        }
    }

    /**
     * Dialogs live in their own window and are often updated after show().
     * A short-lived main-thread ticker localises them while visible.
     */
    fun watchDialog(dialog: Dialog) {
        watchedDialogs.removeAll { it.ref.get() == null }
        watchedDialogs.add(WatchedDialog(WeakReference(dialog), SystemClock.uptimeMillis()))
        if (!dialogTickerScheduled) {
            dialogTickerScheduled = true
            mainHandler.postDelayed(dialogTicker, 120)
        }
    }

    /** True while one of the app's dialogs (or an IME dialog) is on screen. */
    fun hasVisibleDialog(): Boolean = watchedDialogs.any { it.ref.get()?.isShowing == true }

    private val dialogTicker = object : Runnable {
        override fun run() {
            dialogTickerScheduled = false
            val now = SystemClock.uptimeMillis()
            var keepRunning = false
            val iterator = watchedDialogs.iterator()
            while (iterator.hasNext()) {
                val watched = iterator.next()
                val dialog = watched.ref.get()
                if (dialog == null) {
                    iterator.remove()
                    continue
                }
                val alive = dialog.isShowing || now - watched.createdAt < 1500
                if (alive) {
                    keepRunning = true
                    if (dialog.isShowing) localizeTree(dialog.window?.decorView)
                } else {
                    iterator.remove()
                }
            }
            if (keepRunning) {
                dialogTickerScheduled = true
                mainHandler.postDelayed(this, 280)
            }
        }
    }
}
