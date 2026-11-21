package com.fahadali.oneos.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.fahadali.oneos.core.model.OneiosChoices

/**
 * NarceOS's home for iOS 27, laid out like iOS's own Restore screen: Start iOS, Choose IPSW, Features (MobileGestalt),
 * Root mode, Diagnostics. One activity, four screens ([SCREEN]); the views are built here so it needs no layout file.
 * Choices live in the `narce` preferences and in [OneiosChoices.active], which the next Make iOS image sends to the
 * tool as `--feature` / `--store`.
 */
class NarceActivity : AppCompatActivity() {
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var column: LinearLayout
    private val night get() = (resources.configuration.uiMode and 0x30) == 0x20

    private val pickIpsw = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
            }
            val path = OneiosChoices.pathOf(uri.toString())
            if (path == null) {
                android.widget.Toast.makeText(this, "Pick the file from internal storage (Download, Documents): root cannot read other places.", android.widget.Toast.LENGTH_LONG).show()
            } else {
                prefs.edit().putString("ipsw_path", path).putString("ipsw_name", name ?: path.substringAfterLast('/')).apply()
            }
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("narce", Context.MODE_PRIVATE)
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(56), dp(20), dp(24)) }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(if (night) Color.BLACK else 0xFFF4F4F8.toInt())
            addView(column)
        })
        render()
    }

    private fun screen() = intent.getStringExtra(SCREEN) ?: "home"

    private fun selection() = OneiosChoices.Selection(
        prefs.getStringSet("features", emptySet()).orEmpty(),
        prefs.getStringSet("stores", emptySet()).orEmpty(),
    )

    private fun save(features: Set<String>? = null, stores: Set<String>? = null) {
        val e = prefs.edit()
        features?.let { e.putStringSet("features", it) }
        stores?.let { e.putStringSet("stores", it) }
        e.apply()
        OneiosChoices.active = selection()
    }

    private fun render() {
        column.removeAllViews()
        OneiosChoices.active = selection()
        OneiosChoices.ipswPath = prefs.getString("ipsw_path", null)
        when (screen()) {
            "features" -> features()
            "ipsw" -> ipsw()
            "root" -> root()
            "device" -> device()
            else -> home()
        }
    }

    private fun home() {
        header("NarceOS", "Choose what to do with iOS 27 on this phone.")
        card(
            row("▶", "Start iOS", "Switch to iOS 27 and come back to Android the same way") {
                start()
            },
            row("⬇", "Choose IPSW", "Pick Apple's iOS 27 IPSW and the installers (TrollStore, Sileo, Zebra)") { open("ipsw") },
            row("⚙", "Features", "MobileGestalt: iPad mode, Dynamic Island, Always-On, Stage Manager") { open("features") },
            row("◉", "This phone", "Detects the SoC, touch, Wi-Fi and GPU and says what the iOS runtime covers") { open("device") },
            row("#", "Root mode", "Permanent root, or temporary root that ends at the next reboot") { open("root") },
            row("✚", "Diagnostics", "Hardware checks of this phone") { startActivity(Intent(this, OneiosChecksActivity::class.java)) },
        )
        footer("NarceOS · iOS 27.0.1 (24A446) · any rooted ARM64 phone, experimental")
    }

    private fun features() {
        header("Features", "MobileGestalt answers the guest gives. Applied the next time the iOS image is made.")
        val sel = selection()
        val items = listOf(
            Triple("ipad", "iPad mode", "iPad interface on a tablet (no Dynamic Island)"),
            Triple("dynamic-island", "Dynamic Island", "The pill at the top of an iPhone screen"),
            Triple("always-on-display", "Always-On Display", "Always-on lock screen"),
            Triple("stage-manager", "Stage Manager", "Windows on iPad; turns on iPad mode"),
        )
        card(*items.map { (id, t, s) ->
            toggle(t, s, id in sel.features) { on -> save(features = OneiosChoices.toggle(selection().features, id, on)); render() }
        }.toTypedArray())
        footer("Not verified in a running guest: the keys are inferred (see userland/config/features).")
    }

    private fun ipsw() {
        header("Choose IPSW", "Your own iOS 27 IPSW from Apple, so the phone need not download it again.")
        val name = prefs.getString("ipsw_name", null)
        card(row("⬇", if (name == null) "Choose file" else "Chosen: $name", "A .ipsw of iOS 27.0.1 (24A446)") { pickIpsw.launch(arrayOf("*/*")) })
        header("Installers", "TrollStore any time; Sileo and Zebra switch each other off; two at most.")
        val sel = selection()
        card(*listOf("trollstore" to "TrollStore", "sileo" to "Sileo", "zebra" to "Zebra").map { (id, t) ->
            toggle(t, null, id in sel.stores) { on -> save(stores = OneiosChoices.toggleStore(selection().stores, id, on)); render() }
        }.toTypedArray())
        footer("The installers' own files are never in the app: you provide them.")
    }

    private fun root() {
        header("Root mode", "How NarceOS gets root. The app cannot unlock a bootloader or run an exploit: it uses the root you already have.")
        val temp = prefs.getBoolean("temp_root", false)
        card(
            choice("Real root", "KernelSU or Magisk, kept across reboots (needs an unlocked bootloader).", !temp) { prefs.edit().putBoolean("temp_root", false).apply(); render() },
            choice("Temporary root", "Root that lasts until reboot, from an exploit or a PC tool you run. The app only checks it is still there before Start iOS.", temp) { prefs.edit().putBoolean("temp_root", true).apply(); render() },
        )
        footer(if (temp) "After every reboot, get root again, then press Start iOS." else "Root stays after reboot.")
    }

    private fun sh(cmd: String): String = runCatching {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().readText().trim().also { p.waitFor() }
    }.getOrDefault("")

    private fun device() {
        header("This phone", "What the runtime can see. The iOS kernel and drivers are built for one SoC; the rest is read here.")
        val soc = if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else android.os.Build.HARDWARE
        val touch = sh("grep -i -m1 -E 'Name=.*(touch|fts|sec)' /proc/bus/input/devices").substringAfter("Name=").trim('"', ' ')
        val wifi = sh("grep -m1 -E 'DRIVER|MODALIAS' /sys/class/net/wlan0/device/uevent 2>/dev/null")
        val gpu = sh("ls /sys/class/kgsl 2>/dev/null; ls -d /sys/class/misc/mali0 2>/dev/null").lines().firstOrNull { it.isNotBlank() }
        val model = android.os.Build.MODEL
        // runtime/bridges/hw/host_device.c's table (docs/hardware.md 7h): one line per known host.
        data class Known(val match: Boolean, val label: String, val note: String)
        val known = listOf(
            Known(model.startsWith("SM-S928") || soc.contains("SM8650", true), "Galaxy S24 Ultra (SM8650)", "the home device: today's behaviour, byte for byte"),
            Known(model.startsWith("SM-S938") || soc.contains("SM8750", true), "Galaxy S25 Ultra (SM8750)", "same drm2kgsl GPU family; most bridge node names unverified"),
            Known(model.startsWith("SM-S931"), "Galaxy S25 (SM8750)", "same as the S25 Ultra, plus a panel-size fallback"),
            Known(model.startsWith("SM-S948") || soc.contains("SM8850", true), "Galaxy S26 Ultra (SM8850)", "a brightness-cap default; otherwise unverified"),
            Known(model.startsWith("SM-A566") || soc.contains("s5e8855", true), "Galaxy A56 (Exynos 1580)", "no KGSL (Mali/Xclipse): the GPU path falls back to 2D"),
            Known(model.startsWith("SM-X800") || model.startsWith("SM-X806") || soc.contains("SM8450", true), "Galaxy Tab S8+ (SM8450)",
                "same Adreno/KGSL family as the S24 Ultra, so the GPU default is left as-is; nothing here has run on this tablet yet"),
        )
        val match = known.firstOrNull { it.match }
        fun r(a: String, b: String) = row("•", a, b.ifEmpty { "not found" }) {}
        card(
            r("Model", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"),
            r("SoC", soc), r("Touch panel", touch), r("Wi-Fi", wifi), r("GPU", gpu ?: ""),
        )
        footer(when {
            match == null -> "Not in the runtime's device table: the kernel runs the same on any ARM64 phone, but every driver, GPU and CPU default here is untested on this SoC, so iOS most likely will not boot."
            match.label.startsWith("Galaxy S24") -> "Matches the runtime's build (${match.label}): ${match.note}."
            else -> "Recognized as ${match.label}: ${match.note}. Not the home device — try Start iOS to see; xnuhost.log on the phone (oneios-tool ioslog) says what fails first."
        })
    }

    private fun choice(title: String, sub: String, on: Boolean, pick: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)); setOnClickListener { pick() }
        addView(android.widget.RadioButton(context).apply { isChecked = on; isClickable = false })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, 16f, true)); addView(text(sub, 13f, color = 0xFF777777.toInt()))
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    /** Start iOS: with temporary root, root must still be there (it ends at a reboot); then iOS 27's own page. */
    private fun start() {
        if (!prefs.getBoolean("temp_root", false)) return startActivity(OneiosActivity.intent(this))
        Thread {
            val ok = runCatching {
                val p = ProcessBuilder("su", "-c", "id -u").redirectErrorStream(true).start()
                p.inputStream.bufferedReader().readText().trim() == "0" && p.waitFor() == 0
            }.getOrDefault(false)
            runOnUiThread {
                if (ok) startActivity(OneiosActivity.intent(this))
                else androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Root is gone")
                    .setMessage("Temporary root ends at a reboot. Get root again on this phone (the way you did the first time), then press Start iOS.")
                    .setPositiveButton(android.R.string.ok, null).show()
            }
        }.start()
    }

    private fun open(screen: String) = startActivity(Intent(this, NarceActivity::class.java).putExtra(SCREEN, screen))

    // ---- views ----
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(t: String, size: Float, bold: Boolean = false, color: Int? = null) = TextView(this).apply {
        text = t; textSize = size; if (bold) setTypeface(null, Typeface.BOLD)
        setTextColor(color ?: if (night) Color.WHITE else Color.BLACK)
    }

    private fun header(title: String, sub: String) {
        column.addView(text(title, 26f, true).apply { setPadding(0, dp(16), 0, 0) })
        column.addView(text(sub, 17f, color = if (night) 0xFFBBBBBB.toInt() else 0xFF444444.toInt()).apply { setPadding(0, dp(2), 0, dp(14)) })
    }

    private fun footer(t: String) = column.addView(text(t, 12f, color = 0xFF888888.toInt()).apply { gravity = Gravity.CENTER; setPadding(0, dp(18), 0, 0) })

    private fun card(vararg rows: View) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(if (night) 0xFF1C1C2E.toInt() else 0xFFE4E3F3.toInt()) }
            setPadding(dp(16), dp(6), dp(16), dp(6))
        }
        rows.forEach { c.addView(it) }
        column.addView(c)
    }

    private fun row(icon: String, title: String, sub: String, onClick: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12)); setOnClickListener { onClick() }
        addView(text(icon, 22f, color = 0xFF2F5BEA.toInt()).apply { width = dp(40) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, 16f, true)); addView(text(sub, 13f, color = 0xFF777777.toInt()))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(text("›", 22f, color = 0xFF999999.toInt()))
    }

    private fun toggle(title: String, sub: String?, on: Boolean, change: (Boolean) -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(12))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, 16f, true)); if (sub != null) addView(text(sub, 13f, color = 0xFF777777.toInt()))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(Switch(context).apply { isChecked = on; setOnCheckedChangeListener { _, v -> change(v) } })
    }

    companion object {
        const val SCREEN = "screen"
        fun intent(ctx: Context): Intent = Intent(ctx, NarceActivity::class.java)
    }
}
