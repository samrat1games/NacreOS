package com.fahadali.oneos.ui

import android.content.Context
import android.content.SharedPreferences
import com.fahadali.oneos.core.model.NarceUnlock

/**
 * The NarceOS preferences: the iPhone 11 IPSW and the optional SEP key and SEP password file,
 * plus the root mode. One place for the keys [NarceUnlock] names, so the Restore screen and Make
 * iOS image read the same values.
 */
object NarcePrefs {
    private const val LEGACY_KEY_SAP_KEY = "sap_key"
    private const val LEGACY_KEY_SAP_FILE_PATH = "sap_file_path"
    private const val LEGACY_KEY_SAP_FILE_NAME = "sap_file_name"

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

    fun tempRoot(p: SharedPreferences): Boolean = p.getBoolean(NarceUnlock.KEY_TEMP_ROOT, false)

    fun setTempRoot(p: SharedPreferences, temp: Boolean) = p.edit().putBoolean(NarceUnlock.KEY_TEMP_ROOT, temp).apply()
}
