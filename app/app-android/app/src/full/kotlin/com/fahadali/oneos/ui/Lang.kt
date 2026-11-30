package com.fahadali.oneos.ui

import android.content.Context

/** The app's two languages for the screens that draw their own labels. */
object Lang {
    fun en(ctx: Context) = NarcePrefs.language(NarcePrefs.of(ctx)) == "en"

    fun t(ctx: Context, ru: String, en: String) = if (en(ctx)) en else ru
}
