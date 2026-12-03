package com.fahadali.oneos.core.model

/**
 * The package managers NarceOS offers for the iPhone image, and the file each one needs. The list is
 * deliberately the four the owner supplied: Sileo, Filza, TrollStore Helper and NewTerm 3. Sileo, TrollStore
 * Helper and NewTerm are `.deb` packages; Filza is an `.ipa`.
 *
 * A manager is one choice, not a set: the active manager's file is what "Download IPA" puts on the phone
 * for iOS, and "Change/Delete manager" changes or clears that choice. The paths live in [NarceUnlock.PREF_FILE]
 * beside the IPSW, so the image flow reads one preferences file.
 */
object NarceManager {
    const val KEY_ID = "manager_id"
    const val KEY_PATH = "manager_path"
    const val KEY_NAME = "manager_name"

    enum class Item(val id: String, val title: String, val suffix: String, val note: String) {
        SILEO("sileo", "Sileo", ".deb", "Package manager"),
        FILZA("filza", "Filza", ".ipa", "File manager"),
        TROLLSTORE_HELPER("trollstore-helper", "TrollStore Helper", ".deb", "TrollStore's helper"),
        NEWTERM3("newterm3", "NewTerm 3", ".deb", "Terminal"),
    }

    /** The manager with [id]; null for no choice or an id an older build wrote. */
    fun item(id: String?): Item? = Item.entries.firstOrNull { it.id == id }

    /** True when [path] is the kind of file [item] installs (a `.deb`, or Filza's `.ipa`). */
    fun accepts(item: Item, path: String): Boolean = path.endsWith(item.suffix, ignoreCase = true)

    /** The manager row's second line: what is chosen, and whether its file is there. */
    fun summary(id: String?, path: String?, name: String?): String {
        val item = item(id) ?: return "Not set: Sileo, Filza, TrollStore Helper or NewTerm 3"
        if (path.isNullOrBlank()) return if (item == Item.SILEO) "Sileo · downloaded when building the image" else "${item.title} · choose its ${item.suffix} file"
        return "${item.title} · ${name?.takeIf { it.isNotBlank() } ?: path.substringAfterLast('/')}"
    }

    /** What "Download IPA" has to say after a choice: null when [path] fits [item]. */
    fun problem(item: Item, path: String?): String? = when {
        path.isNullOrBlank() -> "Choose the ${item.suffix} file for ${item.title}."
        !accepts(item, path) -> "${item.title} needs a ${item.suffix} file."
        else -> null
    }
}
