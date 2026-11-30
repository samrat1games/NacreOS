package com.fahadali.oneos.ui

import android.content.Context
import android.content.SharedPreferences
import com.fahadali.oneos.core.model.NarceManager
import com.fahadali.oneos.core.model.NarceUnlock

/**
 * The NarceOS preferences: the iPhone18,2 IPSW and the optional SEP key and SEP password file,
 * plus the root mode. One place for the keys [NarceUnlock] names, so the Restore screen and Make
 * iOS image read the same values.
 */
object NarcePrefs {
    private const val LEGACY_KEY_SAP_KEY = "sap_key"
    private const val LEGACY_KEY_SAP_FILE_PATH = "sap_file_path"
    private const val LEGACY_KEY_SAP_FILE_NAME = "sap_file_name"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_THEME = "theme"

    fun of(ctx: Context): SharedPreferences = ctx.getSharedPreferences(NarceUnlock.PREF_FILE, Context.MODE_PRIVATE)

    /** What the Restore screen has now; old SAP preferences are read once as SEP. */
    fun inputs(p: SharedPreferences): NarceUnlock.Inputs = NarceUnlock.Inputs(
        ipswPath = p.getString(NarceUnlock.KEY_IPSW_PATH, null),
        sepKey = p.getString(NarceUnlock.KEY_SEP_KEY, null) ?: p.getString(LEGACY_KEY_SAP_KEY, null),
        sepPasswordPath = p.getString(NarceUnlock.KEY_SEP_FILE_PATH, null) ?: p.getString(LEGACY_KEY_SAP_FILE_PATH, null),
    )

    fun setIpsw(p: SharedPreferences, path: String, name: String?) {
        p.edit()
            .putString(NarceUnlock.KEY_IPSW_PATH, path)
            .putString(NarceUnlock.KEY_IPSW_NAME, name ?: path.substringAfterLast('/'))
            .apply()
    }

    fun setSepKey(p: SharedPreferences, key: String?) {
        val e = p.edit()
        if (key.isNullOrBlank()) e.remove(NarceUnlock.KEY_SEP_KEY) else e.putString(NarceUnlock.KEY_SEP_KEY, key)
        e.apply()
    }

    fun setSepPassword(p: SharedPreferences, path: String, name: String?) {
        p.edit()
            .putString(NarceUnlock.KEY_SEP_FILE_PATH, path)
            .putString(NarceUnlock.KEY_SEP_FILE_NAME, name ?: path.substringAfterLast('/'))
            .apply()
    }

    fun ipswName(p: SharedPreferences): String? = p.getString(NarceUnlock.KEY_IPSW_NAME, null)

    fun sepFileName(p: SharedPreferences): String? =
        p.getString(NarceUnlock.KEY_SEP_FILE_NAME, null) ?: p.getString(LEGACY_KEY_SAP_FILE_NAME, null)

    /** The active manager and its file; [setManager] keeps the file only when [path] is given. */
    fun manager(p: SharedPreferences): NarceManager.Item? = NarceManager.item(p.getString(NarceManager.KEY_ID, null))

    fun managerPath(p: SharedPreferences): String? = p.getString(NarceManager.KEY_PATH, null)

    fun managerName(p: SharedPreferences): String? = p.getString(NarceManager.KEY_NAME, null)

    fun setManager(p: SharedPreferences, item: NarceManager.Item, path: String?, name: String?) {
        val e = p.edit().putString(NarceManager.KEY_ID, item.id)
        if (path == null) {
            e.remove(NarceManager.KEY_PATH).remove(NarceManager.KEY_NAME)
        } else {
            e.putString(NarceManager.KEY_PATH, path)
                .putString(NarceManager.KEY_NAME, name ?: path.substringAfterLast('/'))
        }
        e.apply()
    }

    /** "Change manager" without a file: keep what was chosen for this manager, drop another manager's file. */
    fun selectManager(p: SharedPreferences, item: NarceManager.Item) {
        if (manager(p) == item) return
        p.edit().putString(NarceManager.KEY_ID, item.id).remove(NarceManager.KEY_PATH).remove(NarceManager.KEY_NAME).apply()
    }

    fun clearManager(p: SharedPreferences) {
        p.edit().remove(NarceManager.KEY_ID).remove(NarceManager.KEY_PATH).remove(NarceManager.KEY_NAME).apply()
    }

    /** "ru" (the default) or "en": the app's own screens read it too. */
    fun language(p: SharedPreferences): String = if (p.getString(KEY_LANGUAGE, "ru") == "en") "en" else "ru"

    fun setLanguage(p: SharedPreferences, tag: String) = p.edit().putString(KEY_LANGUAGE, if (tag == "en") "en" else "ru").apply()

    /** "dark" (the Dopamine home's own look), "light" or "system". */
    fun theme(p: SharedPreferences): String = p.getString(KEY_THEME, "dark") ?: "dark"

    fun setTheme(p: SharedPreferences, theme: String) = p.edit().putString(KEY_THEME, theme).apply()

    fun tempRoot(p: SharedPreferences): Boolean = p.getBoolean(NarceUnlock.KEY_TEMP_ROOT, false)

    fun setTempRoot(p: SharedPreferences, temp: Boolean) = p.edit().putBoolean(NarceUnlock.KEY_TEMP_ROOT, temp).apply()
}
