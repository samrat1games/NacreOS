package com.fahadali.oneos.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.fahadali.oneos.BuildConfig
import com.fahadali.oneos.session.OneiosJob

/**
 * The Dopamine-shaped home: a teal dusk, the wordmark, one translucent menu, and the switch at the
 * bottom. No icons: every row is text and a thin chevron. Settings holds the IPSW and the managers;
 * MobileGestalt is its own switchboard; Add IPA/Deb stages packages for the guest; Credits names the
 * people behind the port. The gear, the carousel and every other card are gone from this screen.
 */
class LauncherActivity : AppCompatActivity() {
    private lateinit var primary: Button
    private lateinit var caption: TextView
    private var unsubscribe: (() -> Unit)? = null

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
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        setContentView(build())
    }

    override fun onResume() {
        super.onResume()
        if (!OneiosJob.state.busy) OneiosJob.refresh(this)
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
        val copying = state.copying
        primary.text = when {
            copying -> "Показать прогресс"
            ready -> "Запустить iOS"
            else -> "Настроить"
        }
        primary.isEnabled = true
        caption.text = when {
            state.phase == OneiosJob.Phase.SWITCHING -> "Переключаюсь на iOS…"
            copying -> state.message ?: "Скачиваю OneiOS…"
            status == null -> "Проверяю файлы…"
            ready -> "Всё готово. Одно нажатие — и iOS."
            else -> status.notReady ?: "Нужно скачать OneiOS и образ."
        }
        primary.setOnClickListener {
            when {
                ready -> OneiosSwitchConfirm.show(this)
                else -> startActivity(NarceActivity.intent(this))
            }
        }
    }

    private fun build(): View {
        val root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF0B8F78.toInt(), 0xFF06594F.toInt(), 0xFF023A35.toInt()),
        )

        // Dopamine's soft light behind the title: an oversized translucent oval, no image.
        root.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                colors = intArrayOf(0x33B9F5E4, 0x000B8F78)
                gradientRadius = dp(420).toFloat()
            }
        }, FrameLayout.LayoutParams(dp(760), dp(760)).apply {
            gravity = Gravity.TOP or Gravity.START
            leftMargin = -dp(180)
            topMargin = -dp(230)
        })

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
        scroll.addView(column, ScrollView.LayoutParams(-1, -2))

        column.addView(View(this), LinearLayout.LayoutParams(1, dp(86)))

        column.addView(TextView(this).apply {
            text = "NarceOS"
            textSize = 48f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            letterSpacing = -0.025f
            includeFontPadding = false
        })

        column.addView(TextView(this).apply {
            text = "OneiOS 27 · iPhone 11"
            textSize = 17f
            setTextColor(0xFFD6F4EC.toInt())
            setPadding(0, dp(14), 0, 0)
            includeFontPadding = false
        })
        column.addView(TextView(this).apply {
            text = "by NarceOS"
            textSize = 17f
            setTextColor(0xFF8FC9BE.toInt())
            setPadding(0, dp(2), 0, 0)
            includeFontPadding = false
        })

        column.addView(menu(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(46) })

        column.addView(View(this), LinearLayout.LayoutParams(1, dp(88)))

        caption = TextView(this).apply {
            text = "Проверяю файлы…"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFB9E5DA.toInt())
            maxLines = 3
            setPadding(dp(8), 0, dp(8), dp(12))
        }
        page.addView(caption, LinearLayout.LayoutParams(-1, -2))

        primary = Button(this).apply {
            text = "Настроить"
            textSize = 17f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = RippleDrawable(
                ColorStateList.valueOf(0x40FFFFFF),
                GradientDrawable().apply {
                    cornerRadius = dp(32).toFloat()
                    setColor(0x33234F47)
                    setStroke(dp(1), 0x66D6F4EC)
                },
                null,
            )
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(24), dp(18), dp(24), dp(18))
        }
        page.addView(primary, LinearLayout.LayoutParams(-1, -2))

        page.addView(TextView(this).apply {
            text = "NarceOS ${BuildConfig.VERSION_NAME}"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(0x66D6F4EC)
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
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(0x4D114E46)
                setStroke(dp(1), 0x22FFFFFF)
            }
            setPadding(dp(22), dp(4), dp(22), dp(4))
        }
        card.addView(menuRow("Настройки") { startActivity(NarceActivity.intent(this)) })
        divider(card)
        card.addView(menuRow("Изменение MobileGestalt") { startActivity(Intent(this, MobileGestaltActivity::class.java)) })
        divider(card)
        card.addView(menuRow("Добавить IPA/Deb в систему") { startActivity(Intent(this, AddPackageActivity::class.java)) })
        divider(card)
        card.addView(menuRow("Авторы") { startActivity(Intent(this, TeamActivity::class.java)) })
        return card
    }

    private fun menuRow(title: String, onClick: () -> Unit): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(68)
        setPadding(0, dp(6), 0, dp(6))
        isClickable = true
        isFocusable = true
        foreground = RippleDrawable(
            ColorStateList.valueOf(0x33FFFFFF), null, null,
        )
        addView(TextView(context).apply {
            text = title
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            includeFontPadding = false
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(context).apply {
            text = "›"
            textSize = 24f
            setTextColor(0x99D6F4EC.toInt())
        })
        setOnClickListener { onClick() }
    }

    private fun divider(card: LinearLayout) {
        card.addView(View(this).apply { setBackgroundColor(0x26FFFFFF) },
            LinearLayout.LayoutParams(-1, Math.max(1, dp(0.5).toInt())))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}