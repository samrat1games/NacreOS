package com.fahadali.oneos.ui

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.fahadali.oneos.core.model.NarceUnlock
import com.fahadali.oneos.core.model.OneiosChoices

/**
 * The only settings NarceOS needs: language, theme, and the files a first launch asks for (SEP is
 * optional). No managers, no IPA checks, no icons: the same teal card as the home.
 */
class SettingsActivity : AppCompatActivity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var column: LinearLayout

    private val pickIpsw = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val path = OneiosChoices.pathOf(uri.toString())
        if (path == null) {
            toast(t("Выберите файл из внутренней памяти (Download, Documents).", "Pick a file from internal storage (Download, Documents)."))
        } else {
            NarcePrefs.setIpsw(prefs, path, displayName(uri))
            recreate()
        }
    }

    private val pickSep = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val path = OneiosChoices.pathOf(uri.toString())
        when {
            path == null -> toast(t("Выберите файл из внутренней памяти (Download, Documents).", "Pick a file from internal storage (Download, Documents)."))
            !NarceUnlock.isSepFile(path) -> toast(t("SEP-файл должен заканчиваться на .sep или .sepkey.", "The SEP file must end in .sep or .sepkey."))
            else -> {
                NarcePrefs.setSepPassword(prefs, path, displayName(uri))
                recreate()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = NarcePrefs.of(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        setContentView(root())
        bars()
    }

    override fun onResume() {
        super.onResume()
        bars()
    }

    private fun bars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !Skin.dark(this@SettingsActivity)
            isAppearanceLightNavigationBars = !Skin.dark(this@SettingsActivity)
        }
    }

    private fun root(): View {
        val p = Skin.of(this)
        val frame = FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, p.background,
            )
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(26), dp(18), dp(26), dp(18))
        }
        frame.addView(page, FrameLayout.LayoutParams(-1, -1))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(column, FrameLayout.LayoutParams(-1, -2))
        render()
        frame.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        return frame
    }

    private fun render() {
        val p = Skin.of(this)
        val en = Lang.en(this)
        column.removeAllViews()
        column.addView(TextView(this).apply {
            text = t("‹  Назад", "‹  Back")
            textSize = 15f
            setTextColor(p.sub)
            setPadding(0, dp(12), 0, dp(18))
            isClickable = true
            setOnClickListener { finish() }
        })
        column.addView(TextView(this).apply {
            text = if (en) "Settings" else "Настройки"
            textSize = 40f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(p.text)
            includeFontPadding = false
        })
        column.addView(TextView(this).apply {
            text = if (en) "Language, theme and the files for the first launch."
                else "Язык, тема и файлы для первого запуска."
            textSize = 15f
            setTextColor(p.sub)
            setPadding(0, dp(8), 0, dp(26))
        })

        val look = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        look.addView(row(
            if (en) "Language" else "Язык",
            if (en) "English" else "Русский",
        ) { askLanguage() })
        divider(look)
        look.addView(row(
            if (en) "Theme" else "Тема",
            themeName(en),
        ) { askTheme() })
        column.addView(card(look), LinearLayout.LayoutParams(-1, -2))

        column.addView(TextView(this).apply {
            text = if (en) "First launch" else "Первый запуск"
            textSize = 13f
            setTextColor(p.faint)
            setPadding(dp(4), dp(28), 0, dp(8))
        })
        val files = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        files.addView(row(
            "SEP",
            NarcePrefs.sepFileName(prefs) ?: if (en) "Not chosen · optional" else "Не выбран · необязательно",
        ) { pickSep.launch(arrayOf("*/*")) })
        divider(files)
        files.addView(row(
            "IPSW",
            NarcePrefs.ipswName(prefs) ?: if (en) "Not chosen" else "Не выбран",
        ) { pickIpsw.launch(arrayOf("*/*")) })
        column.addView(card(files), LinearLayout.LayoutParams(-1, -2))

        column.addView(TextView(this).apply {
            text = if (en) "SEP is only needed if your restore has one. IPSW is asked on the first launch."
                else "SEP нужен только если он есть в вашей прошивке. IPSW спросится при первом запуске."
            textSize = 12f
            setTextColor(p.faint)
            setPadding(dp(4), dp(16), 0, 0)
        })
    }

    private fun card(content: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(26).toFloat()
            setColor(Skin.of(this@SettingsActivity).card)
            setStroke(dp(1), Skin.of(this@SettingsActivity).stroke)
        }
        setPadding(dp(22), dp(4), dp(22), dp(4))
        addView(content, LinearLayout.LayoutParams(-1, -2))
    }

    private fun row(title: String, value: String, onClick: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(68)
        setPadding(0, dp(8), 0, dp(8))
        isClickable = true
        isFocusable = true
        foreground = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), null, null)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = title
                textSize = 18f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(Skin.of(this@SettingsActivity).text)
                includeFontPadding = false
            })
            addView(TextView(context).apply {
                text = value
                textSize = 13f
                setTextColor(Skin.of(this@SettingsActivity).sub)
                setPadding(0, dp(4), 0, 0)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(context).apply {
            text = "›"
            textSize = 24f
            setTextColor(Skin.of(this@SettingsActivity).chevron)
        })
        setOnClickListener { onClick() }
    }

    private fun divider(card: LinearLayout) {
        card.addView(View(this).apply { setBackgroundColor(Skin.of(this@SettingsActivity).divider) },
            LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)))
    }

    private fun askLanguage() {
        val en = Lang.en(this)
        AlertDialog.Builder(this)
            .setTitle(if (en) "Language" else "Язык")
            .setItems(arrayOf("Русский", "English")) { _, which ->
                val tag = if (which == 1) "en" else "ru"
                NarcePrefs.setLanguage(prefs, tag)
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                recreate()
            }
            .show()
    }

    private fun askTheme() {
        val en = Lang.en(this)
        val labels = if (en) arrayOf("Dark", "Light", "System") else arrayOf("Тёмная", "Светлая", "Системная")
        AlertDialog.Builder(this)
            .setTitle(if (en) "Theme" else "Тема")
            .setItems(labels) { _, which ->
                val theme = when (which) { 1 -> "light"; 2 -> "system"; else -> "dark" }
                NarcePrefs.setTheme(prefs, theme)
                applyNight(theme)
                recreate()
            }
            .show()
    }

    private fun applyNight(theme: String) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                "light" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                "system" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            },
        )
    }

    private fun themeName(en: Boolean): String = when (NarcePrefs.theme(prefs)) {
        "light" -> if (en) "Light" else "Светлая"
        "system" -> if (en) "System" else "Системная"
        else -> if (en) "Dark" else "Тёмная"
    }

    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        }
    }.getOrNull()

    private fun t(ru: String, en: String) = if (Lang.en(this)) en else ru

    private fun toast(text: String) = android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
