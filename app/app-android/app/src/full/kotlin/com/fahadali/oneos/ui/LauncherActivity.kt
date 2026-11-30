package com.fahadali.oneos.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.fahadali.oneos.BuildConfig
import com.fahadali.oneos.core.model.OneiosChoices
import com.fahadali.oneos.session.OneiosJob
import java.io.File

/**
 * The Dopamine-shaped home: a teal dusk, the wordmark, one translucent menu, and the switch at the
 * bottom. No icons: every row is text and a thin chevron. Settings is language and theme;
 * MobileGestalt is its own switchboard; Add IPA/Deb stages packages; Credits names the port.
 *
 * Запустить iOS goes straight to the switch. The first tap asks for the IPSW only; SEP stays
 * optional and can be picked in Settings. The big radial light of the first build is gone (it was
 * an oversized transparent layer over the whole screen) and the root status is read once per
 * process, not on every resume: those two were the visible lag.
 */
class LauncherActivity : AppCompatActivity() {
    private lateinit var primary: Button
    private lateinit var caption: TextView
    private var unsubscribe: (() -> Unit)? = null

    private val pickIpsw = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val path = OneiosChoices.pathOf(uri.toString())
        if (path == null) {
            toast(if (Lang.en(this)) "Pick the IPSW from internal storage (Download, Documents)." else "Выберите IPSW из внутренней памяти (Download, Documents).")
        } else {
            NarcePrefs.setIpsw(NarcePrefs.of(this), path, displayName(uri))
            toast(if (Lang.en(this)) "IPSW saved. SEP is optional in Settings." else "IPSW сохранён. SEP можно добавить в настройках.")
            beginSwitch()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("browse_systems", false)) {
            startActivity(Intent(this, SystemsActivity::class.java))
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !Skin.dark(this@LauncherActivity)
            isAppearanceLightNavigationBars = !Skin.dark(this@LauncherActivity)
        }
        setContentView(build())
    }

    override fun onResume() {
        super.onResume()
        // One read per process: the old onResume refresh called root every time the home came back.
        if (OneiosJob.state.status == null && !OneiosJob.state.busy) OneiosJob.refresh(this)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !Skin.dark(this@LauncherActivity)
            isAppearanceLightNavigationBars = !Skin.dark(this@LauncherActivity)
        }
    }

    override fun onStart() {
        super.onStart()
        unsubscribe = OneiosJob.observe { bind(it) }
    }

    override fun onStop() {
        unsubscribe?.invoke()
        unsubscribe = null
        super.onStop()
    }

    private fun bind(state: OneiosJob.State) {
        val status = state.status
        val ready = status?.ready == true
        primary.text = if (Lang.en(this)) "Launch iOS" else "Запустить iOS"
        primary.isEnabled = true
        caption.text = when {
            state.phase == OneiosJob.Phase.SWITCHING -> if (Lang.en(this)) "Switching to iOS…" else "Переключаюсь на iOS…"
            state.busy -> state.message ?: if (Lang.en(this)) "Working…" else "Работаю…"
            status == null -> if (Lang.en(this)) "Checking…" else "Проверяю…"
            ipsw() == null ->
                if (Lang.en(this)) "IPSW is needed: it is asked on the first tap." else "Нужен IPSW: он спросится при первом нажатии."
            ready -> if (Lang.en(this)) "Ready. One tap and iOS starts." else "Готово. Одно нажатие — и iOS."
            else -> status.notReady ?: if (Lang.en(this)) "Needs the runtime and an image." else "Нужен runtime и образ."
        }
    }

    private fun build(): View {
        val p = Skin.of(this)
        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, p.background)
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(26), dp(18), dp(26), dp(10))
        }
        root.addView(page, FrameLayout.LayoutParams(-1, -1))

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(column, FrameLayout.LayoutParams(-1, -2))

        column.addView(View(this), LinearLayout.LayoutParams(1, dp(86)))

        column.addView(TextView(this).apply {
            text = "NarceOS"
            textSize = 48f
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
            letterSpacing = -0.025f
            includeFontPadding = false
        })

        column.addView(TextView(this).apply {
            text = "iOS 27"
            textSize = 17f
            setTextColor(p.sub)
            setPadding(0, dp(14), 0, 0)
            includeFontPadding = false
        })
        column.addView(TextView(this).apply {
            text = "Version ${BuildConfig.VERSION_NAME}"
            textSize = 17f
            setTextColor(p.faint)
            setPadding(0, dp(2), 0, 0)
            includeFontPadding = false
        })

        column.addView(menu(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(46) })
        column.addView(View(this), LinearLayout.LayoutParams(1, dp(88)))

        caption = TextView(this).apply {
            text = if (Lang.en(this@LauncherActivity)) "Checking…" else "Проверяю…"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(p.sub)
            maxLines = 3
            setPadding(dp(8), 0, dp(8), dp(12))
        }
        page.addView(caption, LinearLayout.LayoutParams(-1, -2))

        primary = Button(this).apply {
            text = if (Lang.en(this@LauncherActivity)) "Launch iOS" else "Запустить iOS"
            textSize = 17f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.pillText)
            background = RippleDrawable(
                ColorStateList.valueOf(if (Skin.dark(this@LauncherActivity)) 0x40FFFFFF else 0x33FFFFFF),
                GradientDrawable().apply {
                    cornerRadius = dp(32).toFloat()
                    setColor(p.pill)
                    setStroke(dp(1), p.pillStroke)
                },
                null,
            )
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(24), dp(18), dp(24), dp(18))
            setOnClickListener { launchIos() }
        }
        page.addView(primary, LinearLayout.LayoutParams(-1, -2))

        page.addView(TextView(this).apply {
            text = "NarceOS ${BuildConfig.VERSION_NAME}"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(if (Skin.dark(this@LauncherActivity)) 0x66D6F4EC else 0x884B8B80.toInt())
            setPadding(0, dp(10), 0, dp(2))
        }, LinearLayout.LayoutParams(-1, -2))

        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        return root
    }

    /** The four rows, in Dopamine's order, without a single icon. */
    private fun menu(): View {
        val p = Skin.of(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(p.card)
                setStroke(dp(1), p.stroke)
            }
            setPadding(dp(22), dp(4), dp(22), dp(4))
        }
        card.addView(menuRow(Lang.t(this, "Настройки", "Settings")) {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        divider(card)
        card.addView(menuRow(Lang.t(this, "Изменение MobileGestalt", "MobileGestalt changes")) {
            startActivity(Intent(this, MobileGestaltActivity::class.java))
        })
        divider(card)
        card.addView(menuRow(Lang.t(this, "Добавить IPA/Deb в систему", "Add IPA/Deb to the system")) {
            startActivity(Intent(this, AddPackageActivity::class.java))
        })
        divider(card)
        card.addView(menuRow(Lang.t(this, "Авторы", "Credits")) {
            startActivity(Intent(this, TeamActivity::class.java))
        })
        return card
    }

    private fun menuRow(title: String, onClick: () -> Unit): View {
        val p = Skin.of(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(68)
            setPadding(0, dp(6), 0, dp(6))
            isClickable = true
            isFocusable = true
            foreground = RippleDrawable(
                ColorStateList.valueOf(if (Skin.dark(this@LauncherActivity)) 0x33FFFFFF else 0x22073D35), null, null,
            )
            addView(TextView(context).apply {
                text = title
                textSize = 19f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Skin.of(this@LauncherActivity).text)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(TextView(context).apply {
                text = "›"
                textSize = 24f
                setTextColor(Skin.of(this@LauncherActivity).chevron)
            })
            setOnClickListener { onClick() }
        }
    }

    private fun divider(card: LinearLayout) {
        card.addView(View(this).apply { setBackgroundColor(Skin.of(this@LauncherActivity).divider) },
            LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)))
    }

    /** The one button: a running job opens its progress, a missing IPSW asks for it, otherwise switch now. */
    private fun launchIos() {
        if (OneiosJob.state.busy) {
            startActivity(OneiosSwitchActivity.intent(this))
            return
        }
        if (ipsw() == null) {
            toast(if (Lang.en(this)) "Choose the IPSW to start." else "Выберите IPSW для запуска.")
            pickIpsw.launch(arrayOf("*/*"))
            return
        }
        beginSwitch()
    }

    private fun beginSwitch() {
        // No manager check, no second setup screen: the switch's own preflight speaks if it refuses.
        OneiosJob.switch(this, true, true)
        if (OneiosJob.state.busy) startActivity(OneiosSwitchActivity.intent(this))
    }

    /** The saved IPSW, when the file is still readable; a path from a backup or a deleted file is not ready. */
    private fun ipsw(): String? = NarcePrefs.inputs(NarcePrefs.of(this)).ipswPath?.takeIf { File(it).isFile }

    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else null
        }
    }.getOrNull()

    private fun toast(text: String) = android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
