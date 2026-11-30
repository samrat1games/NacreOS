package com.fahadali.oneos.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import java.io.File

/** Add IPA/Deb: pick a package, keep it in NarceOS, and show what is ready for the guest. No icons. */
class AddPackageActivity : AppCompatActivity() {
    private lateinit var column: LinearLayout
    private lateinit var status: TextView
    private val dir get() = File(filesDir, "guest-packages").apply { mkdirs() }

    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        copy(uri)
    }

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
            text = "Добавить IPA/Deb"
            textSize = 34f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            letterSpacing = -0.02f
        })
        column.addView(TextView(this).apply {
            text = "Пакет сохранится в NarceOS и попадёт в общий список пакетов для iOS."
            textSize = 14f
            setTextColor(0xFFB9E5DA.toInt())
            setPadding(0, dp(8), 0, dp(22))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(0x4D114E46)
                setStroke(dp(1), 0x22FFFFFF)
            }
            setPadding(dp(20), dp(4), dp(20), dp(4))
        }
        card.addView(row("Выбрать .ipa или .deb") { pick.launch(arrayOf("*/*")) })
        column.addView(card, LinearLayout.LayoutParams(-1, -2))

        status = TextView(this).apply {
            text = ""
            textSize = 13f
            setTextColor(0xFFB9E5DA.toInt())
            setPadding(0, dp(16), 0, dp(4))
        }
        column.addView(status)

        val files = dir.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty()
        if (files.isEmpty()) {
            column.addView(TextView(this).apply {
                text = "Пока ничего не добавлено."
                textSize = 13f
                setTextColor(0x99D6F4EC.toInt())
                setPadding(0, dp(8), 0, 0)
            })
        } else {
            val list = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(24).toFloat()
                    setColor(0x4D114E46)
                    setStroke(dp(1), 0x22FFFFFF)
                }
                setPadding(dp(20), dp(4), dp(20), dp(4))
            }
            files.forEachIndexed { i, f ->
                list.addView(packageRow(f))
                if (i != files.lastIndex) list.addView(View(this).apply { setBackgroundColor(0x26FFFFFF) },
                    LinearLayout.LayoutParams(-1, 1))
            }
            column.addView(list, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        }
    }

    private fun row(title: String, onClick: () -> Unit): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(68)
        setPadding(0, dp(6), 0, dp(6))
        isClickable = true
        isFocusable = true
        foreground = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null)
        addView(TextView(context).apply {
            text = title
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(context).apply {
            text = "›"
            textSize = 24f
            setTextColor(0x99D6F4EC.toInt())
        })
        setOnClickListener { onClick() }
    }

    private fun packageRow(f: File): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(62)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = f.name
                textSize = 15f
                setTextColor(Color.WHITE)
            })
            addView(TextView(context).apply {
                text = "${f.length() / 1024 / 1024} МБ · ${f.extension.lowercase()}"
                textSize = 12f
                setTextColor(0x99D6F4EC.toInt())
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(context).apply {
            text = "Удалить"
            textSize = 13f
            setTextColor(0xFFB9E5DA.toInt())
            setPadding(dp(12), dp(8), 0, dp(8))
            setOnClickListener {
                f.delete()
                render()
            }
        })
    }

    private fun copy(uri: Uri) {
        val name = displayName(uri).substringAfterLast('/')
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext != "ipa" && ext != "deb") {
            toast("Нужен файл .ipa или .deb")
            return
        }
        status.text = "Копирую $name…"
        Thread {
            val result = runCatching {
                val safe = name.replace(Regex("[^A-Za-zА-Яа-я0-9._ -]"), "_")
                val out = File(dir, if (safe.isBlank()) "package.$ext" else safe)
                contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Не удалось открыть файл" }
                    out.outputStream().use { input.copyTo(it) }
                }
                out
            }
            runOnUiThread {
                result.onSuccess { toast("${it.name} добавлен в NarceOS") }
                    .onFailure { toast(it.message ?: "Не удалось добавить файл") }
                render()
            }
        }.start()
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return uri.lastPathSegment ?: "package"
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}