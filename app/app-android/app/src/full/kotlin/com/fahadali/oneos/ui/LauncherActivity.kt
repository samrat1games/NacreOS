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
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.fahadali.oneos.BuildConfig
import com.fahadali.oneos.R
import com.fahadali.oneos.session.OneiosJob

/**
 * The whole home: one screen, one button (the owner's ask, 2026-11-30, "like Dopamine"). The state of the
 * iOS files is the only line of text; the button starts the switch when they are ready and opens the set-up
 * home (NarceActivity, the IPSW gate) when they are not. The gear opens Advanced; the Android systems and every
 * other screen stay reachable from there, not from here. No logo, no carousel, no cards.
 */
class LauncherActivity : AppCompatActivity() {
    private lateinit var primary: Button
    private lateinit var caption: TextView
    private var unsubscribe: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A caller that wants the old Android panel (EnvironmentActivity) still gets it.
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
        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF07070D.toInt(), 0xFF151024.toInt()))
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(24), dp(28), dp(24))
        }
        root.addView(column, FrameLayout.LayoutParams(-1, -1))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(TextView(this).apply {
            text = "NarceOS"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFEDE9FF.toInt())
            letterSpacing = 0.02f
        }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(TextView(this).apply {
            text = "⚙"
            textSize = 24f
            setTextColor(0xFFB9A7FF.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                startActivity(Intent(this@LauncherActivity, AdvancedActivity::class.java))
            }
        })
        column.addView(bar, LinearLayout.LayoutParams(-1, -2))

        column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        column.addView(TextView(this).apply {
            text = "iOS 27"
            textSize = 54f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFF7F5FF.toInt())
            letterSpacing = -0.02f
        })
        column.addView(TextView(this).apply {
            text = "OneiOS"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(0xFFB9A7FF.toInt())
            setPadding(0, dp(4), 0, 0)
        })

        column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        primary = Button(this).apply {
            text = "Настроить"
            textSize = 18f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = RippleDrawable(
                ColorStateList.valueOf(0x40FFFFFF),
                GradientDrawable().apply {
                    cornerRadius = dp(40).toFloat()
                    setColor(0xFF6C4DFF.toInt())
                },
                null,
            )
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(24), dp(20), dp(24), dp(20))
        }
        column.addView(primary, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        caption = TextView(this).apply {
            text = "Проверяю файлы…"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFB9A7FF.toInt())
            maxLines = 4
            setPadding(dp(8), dp(18), dp(8), 0)
        }
        column.addView(caption, LinearLayout.LayoutParams(-1, -2))

        column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        column.addView(TextView(this).apply {
            text = "NarceOS ${BuildConfig.VERSION_NAME}"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(0x66EDE9FF)
        }, LinearLayout.LayoutParams(-1, -2))

        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        return root
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
