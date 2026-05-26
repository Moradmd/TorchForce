package dev.torchforce.bypass

import android.content.Context
import de.robv.android.xposed.XSharedPreferences

/**
 * Reads module preferences from the hook process via XSharedPreferences (LSPosed).
 * Call [init] once per hooked package before reading values.
 */
object ModulePrefs {
    private const val PREFS_NAME = "dev.torchforce.bypass_preferences"

    const val KEY_ENABLED = "enabled"
    const val KEY_FAKE_LEVEL = "fake_battery_level"
    const val KEY_BYPASS_DIRECT = "bypass_direct"
    const val KEY_DEBUG_LOG = "debug_log"

    private const val DEFAULT_ENABLED = true
    private const val DEFAULT_FAKE_LEVEL = 30
    private const val DEFAULT_BYPASS_DIRECT = true
    private const val DEFAULT_DEBUG_LOG = false

    @Volatile
    private var prefs: XSharedPreferences? = null

    @JvmStatic
    fun init(packageName: String?) {
        if (prefs != null) return
        val xprefs = XSharedPreferences("dev.torchforce.bypass", PREFS_NAME)
        xprefs.makeWorldReadable()
        xprefs.reload()
        prefs = xprefs
        HookLog.d("Prefs loaded in $packageName")
    }

    @JvmStatic
    fun reload() {
        prefs?.reload()
    }

    @JvmStatic
    fun isEnabled(): Boolean = prefs?.getBoolean(KEY_ENABLED, DEFAULT_ENABLED) ?: DEFAULT_ENABLED

    @JvmStatic
    fun fakeBatteryLevel(): Int {
        val level = prefs?.getInt(KEY_FAKE_LEVEL, DEFAULT_FAKE_LEVEL) ?: DEFAULT_FAKE_LEVEL
        return level.coerceIn(25, 100)
    }

    @JvmStatic
    fun isBypassDirect(): Boolean =
        prefs?.getBoolean(KEY_BYPASS_DIRECT, DEFAULT_BYPASS_DIRECT) ?: DEFAULT_BYPASS_DIRECT

    @JvmStatic
    fun isDebugLog(): Boolean =
        prefs?.getBoolean(KEY_DEBUG_LOG, DEFAULT_DEBUG_LOG) ?: DEFAULT_DEBUG_LOG

    /** Keys and defaults for the settings UI (non-Xposed context). */
    object Ui {
        fun defaultPrefs(context: Context) =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        fun ensureDefaults(context: Context) {
            val p = defaultPrefs(context)
            if (!p.contains(KEY_ENABLED)) {
                p.edit()
                    .putBoolean(KEY_ENABLED, DEFAULT_ENABLED)
                    .putInt(KEY_FAKE_LEVEL, DEFAULT_FAKE_LEVEL)
                    .putBoolean(KEY_BYPASS_DIRECT, DEFAULT_BYPASS_DIRECT)
                    .putBoolean(KEY_DEBUG_LOG, DEFAULT_DEBUG_LOG)
                    .apply()
            }
        }
    }
}
