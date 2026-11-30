package com.fahadali.oneos.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.WindowCompat
import com.fahadali.oneos.core.model.OneiosChoices

/** MobileGestalt switches, on the same teal dusk as the home. No icons: title, rows, switches. */
class MobileGestaltActivity : AppCompatActivity() {
    private lateinit var column: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF0B8F78.toInt(), 0xFF06594F.toInt(), 0xFF023A35.toInt()),
        )
        val scroll = ScrollView(this).apply { isFillViewport = true }
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(26), dp(22), dp(26), dp(28))
        }
        scroll.addView(column)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(root)
        render()
    }

    private fun render() {
        column.removeAllViews()
        column.addView(TextView(this).apply {
            text = "Назад"
            textSize = 15f
            setTextColor(0xFFB9E5DA.toInt())
            setPadding(0, dp(6), 0, dp(18))
            setOnClickListener { finish() }
        })
        column.addView(TextView(this).apply {
            text = "MobileGestalt"
            textSize = 34f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            letterSpacing = -0.02f
        })
        column.addView(TextView(this).apply {
            text = "Включите или отключите функции iOS. Изменения применятся при следующей сборке образа."
            textSize = 14f
            setTextColor(0xFFB9E5DA.toInt())
            setPadding(0, dp(8), 0, dp(22))
        })

        val selection = read()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(0x4D114E46)
                setStroke(dp(1), 0x22FFFFFF)
            }
            setPadding(dp(20), dp(4), dp(20), dp(4))
        }
        val items = listOf(
            Triple("ipad", "iPad mode", "Интерфейс iPad на планшете"),
            Triple("dynamic-island", "Dynamic Island", "Пилюля вверху экрана iPhone"),
            Triple("always-on-display", "Always-On Display", "Экран всегда включён"),
            Triple("stage-manager", "Stage Manager", "Окна на iPad; включает iPad mode"),
        )
        items.forEachIndexed { i, (id, title, sub) ->
            card.addView(toggle(title, sub, id in selection.features) { on ->
                save(OneiosChoices.toggle(read().features, id, on))
            })
            if (i != items.lastIndex) card.addView(View(this).apply { setBackgroundColor(0x26FFFFFF) },
                LinearLayout.LayoutParams(-1, 1))
        }
        column.addView(card, LinearLayout.LayoutParams(-1, -2))

        column.addView(TextView(this).apply {
            text = "Ключи выведены из userland/config/features и проверяются при сборке образа."
            textSize = 12f
            setTextColor(0x99B9E5DA.toInt())
            setPadding(0, dp(16), 0, 0)
        })
    }

    private fun toggle(title: String, sub: String, on: Boolean, change: (Boolean) -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(72)
            setPadding(0, dp(8), 0, dp(8))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(context).apply {
                    text = title
                    textSize = 17f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                })
                addView(TextView(context).apply {
                    text = sub
                    textSize = 12f
                    setTextColor(0x99D6F4EC.toInt())
                    setPadding(0, dp(2), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(SwitchCompat(context).apply {
                isChecked = on
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                trackTintList = ColorStateList.valueOf(if (on) 0xCC5FE0C4.toInt() else 0x5577AFA3)
                setOnCheckedChangeListener { _, v -> change(v) }
            })
        }

    private fun read(): OneiosChoices.Selection {
        val p = NarcePrefs.of(this)
        return OneiosChoices.Selection(p.getStringSet("features", emptySet()).orEmpty(),
            p.getStringSet("stores", emptySet()).orEmpty())
    }

    private fun save(features: Set<String>) {
        NarcePrefs.of(this).edit().putStringSet("features", features).apply()
        OneiosChoices.active = read()
        render()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}