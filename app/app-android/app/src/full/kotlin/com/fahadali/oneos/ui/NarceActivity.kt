package com.fahadali.oneos.ui

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.fahadali.oneos.R
import com.fahadali.oneos.core.model.NarceManager
import com.fahadali.oneos.core.model.NarceUnlock
import com.fahadali.oneos.core.model.OneiosChoices

/**
 * NarceOS's Material You home for the iPhone18,2 image: Выберете IPSW (the IPSW and the optional SEP
 * key and password), Скачать IPA (Sileo, Filza, TrollStore Helper or NewTerm 3 and its package file),
 * Поменять/Удалить менеджер, then Запустить iOS. Features, This phone, Root mode and Diagnostics are
 * under Ещё. The Android systems are not offered here; the chooser is iOS only.
 *
 * The palette is Android's dynamic tonal palette (`system_accent1_*`, `system_neutral*_*`), so the
 * screen takes its colours from the wallpaper on Android 12+ and keeps Material 3's shapes: 28 dp
 * cards, pill buttons and tonal icon circles.
 *
 * Choices live in the `narce` preferences ([NarcePrefs]) and in [OneiosChoices], which the next
 * Make iOS image sends to the tool as `--feature` / `--store`. Запустить iOS and Make iOS image
 * both refuse to start until [NarceUnlock.Inputs.ready]: the IPSW is required, SEP is optional.
 */
class NarceActivity : AppCompatActivity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var column: LinearLayout
    private var pickingManager: NarceManager.Item? = null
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

    private val pickSep = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = displayName(uri)
            val path = OneiosChoices.pathOf(uri.toString())
            if (path == null) {
                toast("Pick the SEP file from internal storage (Download, Documents): root cannot read other places.")
            } else if (!NarceUnlock.isSepFile(path)) {
                toast("The SEP password file must end in .sep (or .sepkey).")
            } else {
                NarcePrefs.setSepPassword(prefs, path, name)
            }
            render()
        }
    }

    private val pickManager = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val item = pickingManager
            if (item == null) {
                toast("Choose the manager first.")
            } else {
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val path = OneiosChoices.pathOf(uri.toString())
                if (path == null) {
                    toast("Pick the file from internal storage (Download, Documents): root cannot read other places.")
                } else {
                    val problem = NarceManager.problem(item, path)
                    if (problem != null) toast(problem) else NarcePrefs.setManager(prefs, item, path, displayName(uri))
                }
            }
        }
        pickingManager = null
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = NarcePrefs.of(this)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(36))
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(this@NarceActivity.background)
            addView(column)
        })
        window.statusBarColor = background
        window.navigationBarColor = background
        window.decorView.systemUiVisibility =
            if (night) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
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
            "managers" -> managers()
            "more" -> more()
            "root" -> root()
            "device" -> device()
            else -> home()
        }
    }

    private fun home() {
        val inputs = NarcePrefs.inputs(prefs)
        val manager = NarcePrefs.manager(prefs)
        header("NarceOS", "iPhone18,2 · any iOS build · Material You")
        card(
            row("↓", "Выберете IPSW",
                NarcePrefs.ipswName(prefs)?.let { "iPhone18,2 · $it" } ?: inputs.summary()) { open("unlock") },
            row("⇩", "Скачать IPA",
                NarceManager.summary(manager?.id, NarcePrefs.managerPath(prefs), NarcePrefs.managerName(prefs))) { chooseIpa() },
            row("◇", "Поменять/Удалить менеджер",
                manager?.let { "${it.title} · ${it.note}" } ?: "Sileo, Filza, TrollStore Helper or NewTerm 3") { open("managers") },
        )
        card(
            row("▶", "Запустить iOS", if (inputs.problem() == null) "IPSW ready · switch to iOS" else inputs.problem()!!) { start() },
            row("✦", "Features", "Dynamic Island, Always-On, Stage Manager") { open("features") },
            row("◉", "This phone", "What the runtime sees on this Galaxy") { open("device") },
            row("⚙", "Ещё", "Set up iOS, root mode, diagnostics") { open("more") },
        )
        footer("NarceOS · ${NarceUnlock.TARGET_NAME} (${NarceUnlock.TARGET_IDENTIFIER}) · any iOS · experimental")
    }

    /** The boot mark, at the top of home: the same drawing the boot layer shows. */
    private fun brand() {
        column.addView(ImageView(this).apply {
            setImageResource(R.drawable.oneos_boot_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "NarceOS"
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply { topMargin = dp(8) }
        })
    }

    /** Ask which package this is for, then open the file picker. */
    private fun chooseIpa() {
        val labels = NarceManager.Item.entries.map { "${it.title}  (${it.suffix}) — ${it.note}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Скачать IPA")
            .setItems(labels) { _, which ->
                pickingManager = NarceManager.Item.entries[which]
                pickManager.launch(arrayOf("*/*"))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** One active manager; the list is the four packages, never a set. */
    private fun managers() {
        header("Manager", "One manager at a time. Its file is the one \"Скачать IPA\" keeps for iOS.")
        val current = NarcePrefs.manager(prefs)
        card(*NarceManager.Item.entries.map { item ->
            choice(item.title, "${item.note} · ${item.suffix}", current == item) {
                NarcePrefs.selectManager(prefs, item)
                render()
            }
        }.toTypedArray())
        if (current != null) {
            card(row("✕", "Удалить менеджер", "${current.title} and its chosen file") {
                NarcePrefs.clearManager(prefs)
                render()
            })
        }
        footer("Sileo downloads when the image is built. For other managers, choose a .deb or .ipa you already have.")
    }

    /** Everything that is not one of the three home actions. */
    private fun more() {
        header("Ещё", "Setup, features and checks.")
        card(
            row("↓", "Set up iOS", "Download the NarceOS runtime, then import the image set") {
                startActivity(OneiosSetupActivity.intent(this))
            },
            row("✦", "Features", "Dynamic Island, Always-On, Stage Manager") { open("features") },
            row("◉", "This phone", "What the runtime sees on this Galaxy") { open("device") },
            row("#", "Root mode", "Permanent root, or temporary root that ends at the next reboot") { open("root") },
            row("+", "Diagnostics", "Hardware checks of this phone") { startActivity(Intent(this, OneiosChecksActivity::class.java)) },
        )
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

    /** The IPSW (required) and the two optional SEP rows. The manager lives on its own screen. */
    private fun unlock() {
        header("Выберете IPSW", "The iPhone18,2 IPSW is required. SEP is optional: leave both SEP rows empty if you do not have them.")
        val inputs = NarcePrefs.inputs(prefs)
        val ipswName = NarcePrefs.ipswName(prefs)
        val sepName = NarcePrefs.sepFileName(prefs)
        card(
            row("↓", if (ipswName == null) "Выберете IPSW" else "IPSW: $ipswName",
                "iPhone18,2 (${NarceUnlock.TARGET_IDENTIFIER}) · any iOS .ipsw") { pickIpsw.launch(arrayOf("*/*")) },
            row("◇", NarceUnlock.maskedKey(inputs.sepKey)?.let { "SEP key: $it" } ?: "SEP key · optional",
                "Only if your restore has one (at least ${NarceUnlock.MIN_KEY_LENGTH} characters)") { askSepKey() },
            row("▧", if (sepName == null) "SEP password file · optional" else "SEP password: $sepName",
                "A .sep file with the password; leave empty to skip") { pickSep.launch(arrayOf("*/*")) },
        )
        val problem = inputs.problem()
        header(if (problem == null) "Ready" else "Not ready yet",
            problem ?: "The IPSW is set. Запустить iOS is enabled; SEP can stay empty.")
        if (problem == null) card(pillButton("Запустить iOS") { start() })
        footer("Root reads the files from internal storage (Download, Documents). Nothing is uploaded.")
    }

    private fun askSepKey() {
        val input = EditText(this).apply {
            hint = "SEP key (optional)"
            isSingleLine = true
            setText(prefs.getString(NarceUnlock.KEY_SEP_KEY, ""))
        }
        val frame = FrameLayout(this).apply {
            val d = dp(24)
            setPadding(d, dp(8), d, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("SEP key")
            .setMessage("Optional. Leave it empty to skip SEP. It stays on this phone and is never sent anywhere.")
            .setView(frame)
            .setPositiveButton("Save") { _, _ ->
                val key = NarceUnlock.normaliseKey(input.text?.toString())
                val problem = NarceUnlock.keyProblem(key)
                if (problem != null) toast(problem) else NarcePrefs.setSepKey(prefs, key)
                render()
            }
            .setNeutralButton("Clear") { _, _ -> NarcePrefs.setSepKey(prefs, null); render() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun root() {
        header("Root mode", "How NarceOS gets root. The app cannot unlock a bootloader or run an exploit: it uses the root you already have.")
        val temp = NarcePrefs.tempRoot(prefs)
        card(
            choice("Real root", "KernelSU or Magisk, kept across reboots (needs an unlocked bootloader).", !temp) { NarcePrefs.setTempRoot(prefs, false); render() },
            choice("Temporary root", "Root that lasts until reboot, from an exploit or a PC tool you run. The app only checks it is still there before Запустить iOS.", temp) { NarcePrefs.setTempRoot(prefs, true); render() },
        )
        footer(if (temp) "After every reboot, get root again, then press Запустить iOS." else "Root stays after reboot.")
    }

    private fun sh(cmd: String): String = runCatching {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().readText().trim().also { p.waitFor() }
    }.getOrDefault("")

    private fun device() {
        header("This phone", "iPhone18,2 is the restore target. This Galaxy is the host that runs the image; the runtime tunes what it can from here.")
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
        fun r(a: String, b: String) = row("·", a, b.ifEmpty { "not found" }) {}
        card(
            r("Model", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"),
            r("SoC", soc), r("Touch panel", touch), r("Wi-Fi", wifi), r("GPU", gpu ?: ""),
        )
        footer(when {
            match == null && samsung ->
                "This is a Samsung Galaxy. NarceOS uses the runtime's tuned defaults; this exact phone is not in the table yet, so try Запустить iOS on a spare device and read xnuhost.log (oneios-tool ioslog)."
            match == null ->
                "Not a Samsung Galaxy. The kernel runs on any ARM64 phone, but every driver, GPU and CPU default here is written for Samsung hardware, so iOS most likely will not boot."
            match.label.startsWith("Galaxy S24") -> "Matches the runtime's build (${match.label}): ${match.note}."
            else -> "Recognized as ${match.label}: ${match.note}. Not the home device — try Запустить iOS to see; xnuhost.log on the phone (oneios-tool ioslog) says what fails first."
        })
    }

    private fun choice(title: String, sub: String, on: Boolean, pick: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        setPadding(0, dp(10), 0, dp(10))
        foreground = ripple(primary)
        isClickable = true
        isFocusable = true
        setOnClickListener { pick() }
        addView(RadioButton(context).apply {
            isChecked = on
            isClickable = false
            buttonTintList = ColorStateList.valueOf(primary)
        })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, 0, 0)
            addView(text(title, 16f, true, onBackground))
            addView(text(sub, 13f, false, muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    /** Запустить iOS: the IPSW first ([NarceUnlock.Inputs.ready]), then temporary root, then iOS's page. */
    private fun start() {
        val inputs = NarcePrefs.inputs(prefs)
        OneiosChoices.narce = inputs
        OneiosChoices.ipswPath = inputs.ipswPath
        val problem = inputs.problem()
        if (problem != null) {
            AlertDialog.Builder(this)
                .setTitle("NarceOS needs an IPSW")
                .setMessage("$problem\n\nSet the iPhone18,2 IPSW on Выберете IPSW first. SEP is optional.")
                .setPositiveButton("Выберете IPSW") { _, _ -> open("unlock") }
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
                    .setMessage("Temporary root ends at a reboot. Get root again on this phone (the way you did the first time), then press Запустить iOS.")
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

    // ---- Material You palette ----
    private fun color(id: Int): Int = getColor(id)
    private val background get() = color(if (night) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_10)
    private val cardColor get() = color(if (night) android.R.color.system_neutral2_700 else android.R.color.system_neutral1_0)
    private val onBackground get() = color(if (night) android.R.color.system_neutral1_10 else android.R.color.system_neutral1_900)
    private val muted get() = color(if (night) android.R.color.system_neutral2_200 else android.R.color.system_neutral2_600)
    private val primary get() = color(if (night) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
    private val onPrimary get() = color(if (night) android.R.color.system_accent1_900 else android.R.color.system_accent1_0)
    private val container get() = color(if (night) android.R.color.system_accent1_900 else android.R.color.system_accent1_100)
    private val onContainer get() = color(if (night) android.R.color.system_accent1_100 else android.R.color.system_accent1_900)

    // ---- views ----
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(t: String, size: Float, bold: Boolean = false, color: Int? = null) = TextView(this).apply {
        text = t
        textSize = size
        if (bold) setTypeface(null, Typeface.BOLD)
        setTextColor(color ?: onBackground)
    }

    private fun header(title: String, sub: String) {
        column.addView(text(title, 34f, true, onBackground).apply {
            setPadding(0, dp(8), 0, 0)
            letterSpacing = -0.02f
        })
        column.addView(text(sub, 15f, false, muted).apply { setPadding(0, dp(6), 0, dp(20)) })
    }

    private fun footer(t: String) = column.addView(text(t, 12f, false, muted).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(18), 0, 0)
    })

    private fun rounded(fill: Int, radius: Int) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
    }

    private fun ripple(tint: Int): RippleDrawable = RippleDrawable(
        ColorStateList.valueOf(Color.argb(40, Color.red(tint), Color.green(tint), Color.blue(tint))),
        null,
        null,
    )

    private fun addCard(c: LinearLayout, marginBottom: Int = 14) {
        column.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(marginBottom) })
    }

    private fun card(vararg rows: View) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardColor, 28)
            setPadding(dp(18), dp(8), dp(18), dp(8))
            elevation = dp(1).toFloat()
        }
        rows.forEach { c.addView(it) }
        addCard(c)
    }

    private fun row(icon: String, title: String, sub: String, onClick: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(0, dp(8), 0, dp(8))
        foreground = ripple(primary)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        addView(TextView(context).apply {
            text = icon
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(onContainer)
            background = rounded(container, 20)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, dp(8), 0)
            addView(text(title, 16f, true, onBackground))
            addView(text(sub, 13f, false, muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(text("›", 24f, false, muted))
    }

    private fun pillButton(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 16f
        gravity = Gravity.CENTER
        setTypeface(null, Typeface.BOLD)
        setTextColor(onPrimary)
        setPadding(dp(24), dp(14), dp(24), dp(14))
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(50, 255, 255, 255)),
            rounded(primary, 100),
            null,
        )
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
    }

    private fun toggle(title: String, sub: String?, on: Boolean, change: (Boolean) -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        setPadding(0, dp(10), 0, dp(10))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, 16f, true, onBackground))
            if (sub != null) addView(text(sub, 13f, false, muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(Switch(context).apply {
            isChecked = on
            thumbTintList = ColorStateList.valueOf(primary)
            trackTintList = ColorStateList.valueOf(Color.argb(90, Color.red(primary), Color.green(primary), Color.blue(primary)))
            setOnCheckedChangeListener { _, v -> change(v) }
        })
    }

    companion object {
        const val SCREEN = "screen"
        fun intent(ctx: Context): Intent = Intent(ctx, NarceActivity::class.java)
    }
}

/** One row of the runtime's tuned-host table, as the This phone screen shows it. */
private data class Known(val match: Boolean, val label: String, val note: String)
