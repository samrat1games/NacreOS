package com.fahadali.oneos.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class OneOsApplication : android.app.Application() {
    override fun onCreate() {
        super.onCreate()
        val p = NarcePrefs.of(this)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(NarcePrefs.language(p)))
        AppCompatDelegate.setDefaultNightMode(
            when (NarcePrefs.theme(p)) {
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                "system" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                else -> AppCompatDelegate.MODE_NIGHT_YES
            },
        )
    }
}
