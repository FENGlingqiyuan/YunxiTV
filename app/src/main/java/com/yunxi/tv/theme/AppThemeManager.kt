package com.yunxi.tv.theme

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.util.Log
import android.util.TypedValue
import androidx.core.content.ContextCompat
import com.yunxi.tv.R
import com.yunxi.tv.i18n.I18n

/** Software colour options. The default option is the original Yunxi mint palette. */
enum class AppTheme(
    val id: String,
    val label: String,
    val swatchHex: String,
    val isMc: Boolean = false
) {
    DEFAULT("default", "默认", "#38E0C4"),
    RED("red", "红", "#FF5F6D"),
    ORANGE("orange", "橙", "#FF9D45"),
    YELLOW("yellow", "黄", "#F4D548"),
    GREEN("green", "绿", "#69DB6F"),
    CYAN("cyan", "青", "#28D8F5"),
    BLUE("blue", "蓝", "#5DA2FF"),
    PURPLE("purple", "紫", "#BE8CFF"),
    BLACK("black", "黑", "#11151B"),
    WHITE("white", "白", "#F3F6FA"),
    GRAY("gray", "灰", "#9FACB9"),
    BROWN("brown", "棕", "#C58B5C"),
    PINK("pink", "粉", "#FF83BB"),
    MC("mc", "苦力怕", "#6BD64A", true);

    companion object {
        val all: List<AppTheme> = entries
        private val byId = all.associateBy { it.id }
        fun fromId(id: String?): AppTheme = byId[id] ?: DEFAULT
    }
}

object AppThemeManager {
    @Volatile
    var currentThemeId: String = AppTheme.DEFAULT.id
        private set

    private val overlayResources = mapOf(
        AppTheme.DEFAULT.id to R.style.ThemeOverlay_Yunxi_ColorDefault,
        AppTheme.RED.id to R.style.ThemeOverlay_Yunxi_ColorRed,
        AppTheme.ORANGE.id to R.style.ThemeOverlay_Yunxi_ColorOrange,
        AppTheme.YELLOW.id to R.style.ThemeOverlay_Yunxi_ColorYellow,
        AppTheme.GREEN.id to R.style.ThemeOverlay_Yunxi_ColorGreen,
        AppTheme.CYAN.id to R.style.ThemeOverlay_Yunxi_ColorCyan,
        AppTheme.BLUE.id to R.style.ThemeOverlay_Yunxi_ColorBlue,
        AppTheme.PURPLE.id to R.style.ThemeOverlay_Yunxi_ColorPurple,
        AppTheme.BLACK.id to R.style.ThemeOverlay_Yunxi_ColorBlack,
        AppTheme.WHITE.id to R.style.ThemeOverlay_Yunxi_ColorWhite,
        AppTheme.GRAY.id to R.style.ThemeOverlay_Yunxi_ColorGray,
        AppTheme.BROWN.id to R.style.ThemeOverlay_Yunxi_ColorBrown,
        AppTheme.PINK.id to R.style.ThemeOverlay_Yunxi_ColorPink,
        AppTheme.MC.id to R.style.ThemeOverlay_Yunxi_ColorMc
    )

    private val launcherSuffix = mapOf(
        "default" to "Default", "red" to "Red", "orange" to "Orange", "yellow" to "Yellow",
        "green" to "Green", "cyan" to "Cyan", "blue" to "Blue", "purple" to "Purple",
        "black" to "Black", "white" to "White", "gray" to "Gray", "brown" to "Brown",
        "pink" to "Pink", "mc" to "Mc"
    )

    /** Apply the stored overlay after super.onCreate() and before inflating views. */
    fun applyTo(activity: Activity, id: String) {
        val theme = AppTheme.fromId(id)
        currentThemeId = theme.id
        activity.theme.applyStyle(overlayResources.getValue(theme.id), true)
    }

    fun isMc(): Boolean = currentThemeId == AppTheme.MC.id

    fun current(): AppTheme = AppTheme.fromId(currentThemeId)

    fun launcherComponent(context: Context, themeId: String): ComponentName {
        val targetSuffix = launcherSuffix[themeId] ?: launcherSuffix.getValue("default")
        return ComponentName(context.packageName, "com.yunxi.tv.Launcher$targetSuffix")
    }

    /**
     * Enable the new icon alias. The old aliases must stay enabled until the
     * caller has started a fresh task through the new alias: disabling the
     * alias that owns the current task makes Android remove that task.
     */
    fun enableLauncherAlias(context: Context, themeId: String): Boolean {
        return try {
            context.packageManager.setComponentEnabledSetting(
                launcherComponent(context, themeId),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            true
        } catch (t: Throwable) {
            Log.w("YunxiTheme", "Unable to enable launcher alias", t)
            false
        }
    }

    /** Disable every other launcher alias after switching to [themeId]. */
    fun disableOtherLauncherAliases(context: Context, themeId: String) {
        val pm = context.packageManager
        try {
            for ((id, _) in launcherSuffix) {
                if (id == themeId) continue
                pm.setComponentEnabledSetting(
                    launcherComponent(context, id),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (t: Throwable) {
            Log.w("YunxiTheme", "Unable to disable old launcher aliases", t)
        }
    }

    /**
     * True when exactly the launcher alias matching [themeId] is visible.
     * Data clear can reset the stored theme without resetting the system's
     * component-enabled flags, so MainActivity reconciles at start-up.
     */
    fun isLauncherAliasInSync(context: Context, themeId: String): Boolean {
        val targetId = AppTheme.fromId(themeId).id
        val pm = context.packageManager
        for (theme in AppTheme.all) {
            val state = try {
                pm.getComponentEnabledSetting(launcherComponent(context, theme.id))
            } catch (t: Throwable) {
                return true
            }
            // The default alias is enabled in the manifest; the other aliases
            // are disabled there. COMPONENT_ENABLED_STATE_DEFAULT follows that.
            val enabled = if (theme.id == "default") {
                state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ||
                    state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            if (theme.id == targetId) {
                if (!enabled) return false
            } else {
                if (enabled) return false
                if (theme.id == "default" && state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) return false
            }
        }
        return true
    }

    private fun color(context: Context, attr: Int, fallback: Int): Int {
        val value = TypedValue()
        if (!context.theme.resolveAttribute(attr, value, true)) return fallback
        return when {
            value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT -> value.data
            value.resourceId != 0 -> runCatching { ContextCompat.getColor(context, value.resourceId) }.getOrDefault(fallback)
            else -> fallback
        }
    }

    private fun dimension(context: Context, attr: Int, fallbackDp: Float): Float {
        val value = TypedValue()
        if (!context.theme.resolveAttribute(attr, value, true)) return fallbackDp
        return when {
            value.type == TypedValue.TYPE_DIMENSION -> value.getDimension(context.resources.displayMetrics)
            value.type == TypedValue.TYPE_FLOAT -> value.float * context.resources.displayMetrics.density
            else -> fallbackDp * context.resources.displayMetrics.density
        }
    }

    fun accent(context: Context): Int = color(context, R.attr.yxAccent, 0xFF38E0C4.toInt())
    fun onAccent(context: Context): Int = color(context, R.attr.yxOnAccent, 0xFF06211F.toInt())
    fun accentContainer(context: Context): Int = color(context, R.attr.yxAccentContainer, 0xFF193F41.toInt())
    fun outline(context: Context): Int = color(context, R.attr.yxOutline, 0xFF2D4C5E.toInt())
    fun card(context: Context): Int = color(context, R.attr.yxCard, 0xFF0E202D.toInt())
    fun cardSoft(context: Context): Int = color(context, R.attr.yxCardSoft, 0xFF112A39.toInt())
    fun rootBackground(context: Context): Int = color(context, R.attr.yxRootBg, 0xFF050C13.toInt())
    fun buttonSoft(context: Context): Int = color(context, R.attr.yxButtonSoft, 0xFF193645.toInt())

    fun cornerButton(context: Context): Float = dimension(context, R.attr.yxCornerButton, 13f)
    fun cornerSmall(context: Context): Float = dimension(context, R.attr.yxCornerSmall, 12f)

    fun swatchColor(theme: AppTheme): Int = runCatching { Color.parseColor(theme.swatchHex) }.getOrDefault(Color.GRAY)

    fun displayName(theme: AppTheme): String = I18n.t(theme.label)
}
