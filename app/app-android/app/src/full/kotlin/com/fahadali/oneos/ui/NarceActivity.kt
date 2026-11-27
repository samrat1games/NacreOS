package com.fahadali.oneos.ui

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.fahadali.oneos.core.model.NarceUnlock
import com.fahadali.oneos.core.model.OneiosChoices

/**
 * NarceOS's home for iOS 27, laid out like iOS's own Restore screen: Reboot into iOS, the three
 * Restore files (IPSW, SAP key, SAP password file), Features (MobileGestalt), Root mode,
 * Diagnostics and the Android systems. One activity, five screens ([SCREEN]); the views are built
 * here so it needs no layout file.
 *
 * Choices live in the `narce` preferences ([NarcePrefs]) and in [OneiosChoices], which the next
 * Make iOS image sends to the tool as `--feature` / `--store`. Reboot into iOS and Make iOS image
 * both refuse to start until [NarceUnlock.Inputs.ready]: the IPSW, the SAP key and the SAP password
 * file are the three things the restore asks for. They stay on the phone.
 */
class NarceActivity : AppCompatActivity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var column: LinearLayout
    private val night get() = (resources.configuration.uiMode and 0x30) == 0x20

    private val pickIpsw = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = displayName(uri)
            val path = OneiosChoices.pathOf(uri.toString())
            if (path == null) {
                toast("Pick the file from internal storage (Download, Documents): root cannot read other places.")
            } else {
                NarcePrefs.setIpsw(prefs, path, name)
            }
            render()
        }
    }

    private val pickSap = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = displayName(uri)
            val path = OneiosChoices.pathOf(uri.toString())
            if (path == null) {
                toast("Pick the SAP file from internal storage (Download, Documents): root cannot read other places.")
            } else if (!NarceUnlock.isSapFile(path)) {
                toast("The SAP password file must end in .sap.")
            } else {
                NarcePrefs.setSapPassword(prefs, path, name)
            }
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = NarcePrefs.of(this)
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
        val inputs = NarcePrefs.inputs(prefs)
        OneiosChoices.narce = inputs
        OneiosChoices.ipswPath = inputs.ipswPath
        when (screen()) {
            "features" -> features()
            "unlock", "ipsw" -> unlock()
            "root" -> root()
            "device" -> device()
            else -> home()
        }
    }

    private fun home() {
        val inputs = NarcePrefs.inputs(prefs)
        header("NarceOS", "Restore iOS 27 on this Samsung, then come back to One UI.")
        card(
            row("▶", "Reboot into iOS", "Switch to iOS 27 and come back to Android the same way") { start() },
            row("🔑", "Restore files", inputs.summary()) { open("unlock") },
            row("⬇", "Set up iOS 27", "Download the OneiOS runtime, then import the image set") {
                startActivity(OneiosSetupActivity.intent(this))
            },
            row("⚙", "Features", "MobileGestalt: iPad mode, Dynamic Island, Always-On, Stage Manager") { open("features") },
            row("◉", "This phone", "What NarceOS's runtime can see on this Galaxy") { open("device") },
            row("#", "Root mode", "Permanent root, or temporary root that ends at the next reboot") { open("root") },
            row("✚", "Diagnostics", "Hardware checks of this phone") { startActivity(Intent(this, OneiosChecksActivity::class.java)) },
            row("▤", "Android systems", "NarceOS's switcher: ColorOS, HyperOS, Pixel, LineageOS and more") {
                startActivity(Intent(this, MainActivity::class.java))
            },
        )
        footer("NarceOS · iOS 27.0.1 (24A446) · every Samsung Galaxy model, experimental")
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

    /** The three files the restore needs, and the same installers the IPSW screen had. */
    private fun unlock() {
        header("Restore files", "NarceOS needs these three before it can reboot into iOS. They stay on this phone.")
        val inputs = NarcePrefs.inputs(prefs)
        val ipswName = NarcePrefs.ipswName(prefs)
        val sapName = NarcePrefs.sapFileName(prefs)
        card(
            row("⬇", if (ipswName == null) "Choose IPSW" else "IPSW: $ipswName",
                "Apple's iOS 27.0.1 (24A446) .ipsw") { pickIpsw.launch(arrayOf("*/*")) },
            row("🔑", NarceUnlock.maskedKey(inputs.sapKey)?.let { "SAP key: $it" } ?: "Enter SAP key",
                "The key the restore uses (at least ${NarceUnlock.MIN_KEY_LENGTH} characters)") { askSapKey() },
            row("📄", if (sapName == null) "Choose SAP password file" else "SAP password: $sapName",
                "A .sap file with the password") { pickSap.launch(arrayOf("*/*")) },
        )
        val problem = inputs.problem()
        header(if (problem == null) "Ready" else "Not ready yet", problem ?: "All three are set. Reboot into iOS is enabled.")
        if (problem == null) card(
            row("▶", "Reboot into iOS", "Switch to iOS 27 and come back to Android the same way") { start() },
        )
        footer("Root reads the files from internal storage (Download, Documents). Nothing is uploaded.")

        header("Installers", "TrollStore any time; Sileo and Zebra switch each other off; two at most.")
        val sel = selection()
        card(*listOf("trollstore" to "TrollStore", "sileo" to "Sileo", "zebra" to "Zebra").map { (id, t) ->
            toggle(t, null, id in sel.stores) { on -> save(stores = OneiosChoices.toggleStore(selection().stores, id, on)); render() }
        }.toTypedArray())
    }

    private fun askSapKey() {
        val input = EditText(this).apply {
            hint = "SAP key"
            isSingleLine = true
            setText(prefs.getString(NarceUnlock.KEY_SAP_KEY, ""))
        }
        val frame = FrameLayout(this).apply {
            val d = dp(24)
            setPadding(d, dp(8), d, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("SAP key")
            .setMessage("The key the restore uses. It stays on this phone and is never sent anywhere.")
            .setView(frame)
            .setPositiveButton("Save") { _, _ ->
                val key = NarceUnlock.normaliseKey(input.text?.toString())
                val problem = NarceUnlock.keyProblem(key)
                if (problem != null) toast(problem) else NarcePrefs.setSapKey(prefs, key)
                render()
            }
            .setNeutralButton("Clear") { _, _ -> NarcePrefs.setSapKey(prefs, null); render() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun root() {
        header("Root mode", "How NarceOS gets root. The app cannot unlock a bootloader or run an exploit: it uses the root you already have.")
        val temp = NarcePrefs.tempRoot(prefs)
        card(
            choice("Real root", "KernelSU or Magisk, kept across reboots (needs an unlocked bootloader).", !temp) { NarcePrefs.setTempRoot(prefs, false); render() },
            choice("Temporary root", "Root that lasts until reboot, from an exploit or a PC tool you run. The app only checks it is still there before Reboot into iOS.", temp) { NarcePrefs.setTempRoot(prefs, true); render() },
        )
        footer(if (temp) "After every reboot, get root again, then press Reboot into iOS." else "Root stays after reboot.")
    }

    private fun sh(cmd: String): String = runCatching {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().readText().trim().also { p.waitFor() }
    }.getOrDefault("")

    private fun device() {
        header("This phone", "NarceOS is one GSI-style build for every Samsung Galaxy; the runtime tunes what it can from here.")
        val soc = if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else android.os.Build.HARDWARE
        val touch = sh("grep -i -m1 -E 'Name=.*(touch|fts|sec)' /proc/bus/input/devices").substringAfter("Name=").trim('"', ' ')
        val wifi = sh("grep -m1 -E 'DRIVER|MODALIAS' /sys/class/net/wlan0/device/uevent 2>/dev/null")
        val gpu = sh("ls /sys/class/kgsl 2>/dev/null; ls -d /sys/class/misc/mali0 2>/dev/null").lines().firstOrNull { it.isNotBlank() }
        val model = android.os.Build.MODEL
        val samsung = android.os.Build.MANUFACTURER.equals("samsung", true) || android.os.Build.BRAND.equals("samsung", true)
        // runtime/bridges/hw/host_device.c's table (docs/hardware.md 7h): one line per tuned host.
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
            match == null && samsung ->
                "This is a Samsung Galaxy, so the same NarceOS build is offered here as on every Samsung model. This exact phone is not in the runtime's tuned table yet: the GPU, touch and panel defaults may be wrong, so try Reboot into iOS on a spare device and read xnuhost.log (oneios-tool ioslog)."
            match == null ->
                "Not a Samsung Galaxy. The kernel runs on any ARM64 phone, but every driver, GPU and CPU default here is written for Samsung hardware, so iOS most likely will not boot."
            match.label.startsWith("Galaxy S24") -> "Matches the runtime's build (${match.label}): ${match.note}."
            else -> "Recognized as ${match.label}: ${match.note}. Not the home device — try Reboot into iOS to see; xnuhost.log on the phone (oneios-tool ioslog) says what fails first."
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

    /** Reboot into iOS: the three Restore files first ([NarceUnlock.Inputs.ready]), then temporary root, then iOS 27's page. */
    private fun start() {
        val inputs = NarcePrefs.inputs(prefs)
        OneiosChoices.narce = inputs
        OneiosChoices.ipswPath = inputs.ipswPath
        val problem = inputs.problem()
        if (problem != null) {
            AlertDialog.Builder(this)
                .setTitle("NarceOS needs three files")
                .setMessage("$problem\n\nSet the IPSW, the SAP key and the SAP password file on Restore files first.")
                .setPositiveButton("Restore files") { _, _ -> open("unlock") }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            return
        }
        if (!NarcePrefs.tempRoot(prefs)) return startActivity(OneiosActivity.intent(this))
        Thread {
            val ok = runCatching {
                val p = ProcessBuilder("su", "-c", "id -u").redirectErrorStream(true).start()
                p.inputStream.bufferedReader().readText().trim() == "0" && p.waitFor() == 0
            }.getOrDefault(false)
            runOnUiThread {
                if (ok) startActivity(OneiosActivity.intent(this))
                else AlertDialog.Builder(this).setTitle("Root is gone")
                    .setMessage("Temporary root ends at a reboot. Get root again on this phone (the way you did the first time), then press Reboot into iOS.")
                    .setPositiveButton(android.R.string.ok, null).show()
            }
        }.start()
    }

    private fun open(screen: String) = startActivity(Intent(this, NarceActivity::class.java).putExtra(SCREEN, screen))

    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        }
    }.getOrNull()

    private fun toast(text: String) = android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show()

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

/** One row of the runtime's tuned-host table, as the This phone screen shows it. */
private data class Known(val match: Boolean, val label: String, val note: String)
