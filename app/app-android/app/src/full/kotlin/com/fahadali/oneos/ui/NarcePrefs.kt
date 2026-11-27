package com.fahadali.oneos.ui

import android.content.Context
import android.content.SharedPreferences
import com.fahadali.oneos.core.model.NarceUnlock

/**
 * The NarceOS preferences: the IPSW, the SAP key and the SAP password file, plus the root mode.
 * One place for the keys [NarceUnlock] names, so the Restore screen and Make iOS image read the
 * same values.
 */
object NarcePrefs {
    fun of(ctx: Context): SharedPreferences = ctx.getSharedPreferences(NarceUnlock.PREF_FILE, Context.MODE_PRIVATE)

    /** What the Restore screen has now. */
    fun inputs(p: SharedPreferences): NarceUnlock.Inputs = NarceUnlock.Inputs(
        ipswPath = p.getString(NarceUnlock.KEY_IPSW_PATH, null),
        sapKey = p.getString(NarceUnlock.KEY_SAP_KEY, null),
        sapPasswordPath = p.getString(NarceUnlock.KEY_SAP_FILE_PATH, null),
    )

    fun setIpsw(p: SharedPreferences, path: String, name: String?) {
        p.edit()
            .putString(NarceUnlock.KEY_IPSW_PATH, path)
            .putString(NarceUnlock.KEY_IPSW_NAME, name ?: path.substringAfterLast('/'))
            .apply()
    }

    fun setSapKey(p: SharedPreferences, key: String?) {
        val e = p.edit()
        if (key.isNullOrBlank()) e.remove(NarceUnlock.KEY_SAP_KEY) else e.putString(NarceUnlock.KEY_SAP_KEY, key)
        e.apply()
    }

    fun setSapPassword(p: SharedPreferences, path: String, name: String?) {
        p.edit()
            .putString(NarceUnlock.KEY_SAP_FILE_PATH, path)
            .putString(NarceUnlock.KEY_SAP_FILE_NAME, name ?: path.substringAfterLast('/'))
            .apply()
    }

    fun ipswName(p: SharedPreferences): String? = p.getString(NarceUnlock.KEY_IPSW_NAME, null)

    fun sapFileName(p: SharedPreferences): String? = p.getString(NarceUnlock.KEY_SAP_FILE_NAME, null)

    fun tempRoot(p: SharedPreferences): Boolean = p.getBoolean(NarceUnlock.KEY_TEMP_ROOT, false)

    fun setTempRoot(p: SharedPreferences, temp: Boolean) = p.edit().putBoolean(NarceUnlock.KEY_TEMP_ROOT, temp).apply()
}
