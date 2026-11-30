package com.fahadali.oneos.ui

import android.content.Context
import android.content.res.Configuration

/** The two Dopamine palettes: the reference dusk (default) and a daylight mint for the theme switch. */
object Skin {
    data class Palette(
        val background: IntArray,
        val text: Int,
        val sub: Int,
        val faint: Int,
        val card: Int,
        val stroke: Int,
        val divider: Int,
        val chevron: Int,
        val pill: Int,
        val pillText: Int,
        val pillStroke: Int,
    )

    fun dark(ctx: Context): Boolean = when (NarcePrefs.theme(NarcePrefs.of(ctx))) {
        "light" -> false
        "dark" -> true
        else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    fun of(ctx: Context): Palette = if (dark(ctx)) Palette(
        background = intArrayOf(0xFF0B8F78.toInt(), 0xFF06594F.toInt(), 0xFF023A35.toInt()),
        text = 0xFFFFFFFF.toInt(),
        sub = 0xFFD6F4EC.toInt(),
        faint = 0xFF8FC9BE.toInt(),
        card = 0x4D114E46,
        stroke = 0x22FFFFFF,
        divider = 0x26FFFFFF,
        chevron = 0x99D6F4EC.toInt(),
        pill = 0x4D8FC9BC,
        pillText = 0xFFFFFFFF.toInt(),
        pillStroke = 0x33FFFFFF,
    ) else Palette(
        background = intArrayOf(0xFFF3FBF8.toInt(), 0xFFD8F2E9.toInt(), 0xFFB6E2D5.toInt()),
        text = 0xFF073D35.toInt(),
        sub = 0xFF1F6A5E.toInt(),
        faint = 0xFF4B8B80.toInt(),
        card = 0xCCFFFFFF.toInt(),
        stroke = 0x22073D35,
        divider = 0x1F073D35,
        chevron = 0x88073D35.toInt(),
        pill = 0xE60B8F78.toInt(),
        pillText = 0xFFFFFFFF.toInt(),
        pillStroke = 0x22073D35,
    )
}
