package com.fahadali.oneos.core.model

/**
 * What the owner chose for the iOS image in the app's Features and Choose IPA screens, and the rules for it.
 *
 * Both lists end up as `tweak_args` of the tool's `make-image` (`--feature NAME`, `--store NAME`), which the root
 * tweaks check again with the same rules (oneios-tweaks `config::check_features`, `check_stores`). The ids are those
 * of userland/config/features/NAME.toml and userland/config/stores.toml in the OneiOS repository.
 */
object OneiosChoices {
    /** A MobileGestalt feature: its id, and what it needs or cannot be combined with. */
    enum class Feature(val id: String, val requires: List<String> = emptyList(), val conflicts: List<String> = emptyList()) {
        IPAD("ipad", conflicts = listOf("dynamic-island")),
        DYNAMIC_ISLAND("dynamic-island", conflicts = listOf("ipad")),
        ALWAYS_ON_DISPLAY("always-on-display"),
        STAGE_MANAGER("stage-manager", requires = listOf("ipad")),
    }

    /** An installer the image can carry. TrollStore can always be chosen; Sileo and Zebra exclude each other. */
    enum class Store(val id: String, val excludes: List<String> = emptyList()) {
        TROLLSTORE("trollstore"),
        SILEO("sileo", excludes = listOf("zebra")),
        ZEBRA("zebra", excludes = listOf("sileo")),
    }

    const val MAX_STORES = 2

    data class Selection(val features: Set<String> = emptySet(), val stores: Set<String> = emptySet()) {
        /** The tool's `tweak_args`: features and installers in a fixed order, so the same choice is the same request. */
        fun tweakArgs(sileoDebPath: String? = null): List<String> =
            Feature.entries.filter { it.id in features }.flatMap { listOf("--feature", it.id) } +
                Store.entries.filter { it.id in stores }.flatMap { listOf("--store", it.id) } +
                (sileoDebPath?.let { listOf("--sileo-deb", it) } ?: emptyList())
    }

    /** The choice the next Make iOS image uses; the screens set it when they save, the app when it starts the build. */
    @Volatile
    var active: Selection = Selection()

    /** The owner's own IPSW as an absolute path root can read (the tool's `source`); null: the tool fetches from Apple. */
    @Volatile
    var ipswPath: String? = null

    /** A user-selected Sileo .deb on storage that the root image builder can read. */
    @Volatile
    var sileoDebPath: String? = null

    /** Sileo is the default when no manager or store was selected; an explicit Sileo manager wins over Zebra. */
    fun storesForManager(stores: Set<String>, manager: NarceManager.Item?): Set<String> =
        if (manager == NarceManager.Item.SILEO || (manager == null && stores.isEmpty()))
            toggleStore(stores, "sileo", true) else stores

    /**
     * NarceOS's Restore files: the iPhone18,2 IPSW and the optional SEP key and SEP password file
     * ([NarceUnlock.Inputs]). The NarceOS screen fills it, and Make iOS image refuses to start until
     * the IPSW is ready.
     */
    @Volatile
    var narce: NarceUnlock.Inputs = NarceUnlock.Inputs()

    /**
     * The file path of a picked document on shared storage: `content://com.android.externalstorage.documents/document/primary:Download/x.ipsw`
     * is `/sdcard/Download/x.ipsw`. Null for any other provider (a cloud drive, the Downloads provider): the file
     * must be copied to internal storage first, because root reads paths, not content URIs.
     */
    fun pathOf(uri: String): String? {
        val m = Regex("^content://com\\.android\\.externalstorage\\.documents/(?:tree/[^/]+/)?document/primary(?::|%3A)(.+)$").find(uri) ?: return null
        val rel = java.net.URLDecoder.decode(m.groupValues[1], "UTF-8")
        return if (rel.contains("..")) null else "/sdcard/$rel"
    }

    /** [id] switched on or off. Switching one on turns off what it conflicts with; turning off "ipad" turns off what needs it. */
    fun toggle(features: Set<String>, id: String, on: Boolean): Set<String> {
        val f = Feature.entries.firstOrNull { it.id == id } ?: return features
        val out = features.toMutableSet()
        if (on) {
            out.removeAll(f.conflicts.toSet())
            out.add(id)
            // a feature that needs another one brings it along
            out.addAll(f.requires)
            // bringing a requirement along must not break a conflict of that requirement
            f.requires.forEach { r -> Feature.entries.first { it.id == r }.conflicts.forEach(out::remove) }
        } else {
            out.remove(id)
            Feature.entries.filter { id in it.requires }.forEach { out.remove(it.id) }
        }
        return out
    }

    /**
     * [id] switched on or off. TrollStore is always allowed (it is dropped last when the room is short); Sileo
     * switches Zebra off and the other way round; two at most: a third pushes out the one that is not TrollStore.
     */
    fun toggleStore(stores: Set<String>, id: String, on: Boolean): Set<String> {
        val s = Store.entries.firstOrNull { it.id == id } ?: return stores
        val out = LinkedHashSet(stores)
        if (!on) {
            out.remove(id)
            return out
        }
        out.removeAll(s.excludes.toSet())
        out.add(id)
        while (out.size > MAX_STORES) {
            val victim = out.firstOrNull { it != id && it != Store.TROLLSTORE.id } ?: break
            out.remove(victim)
        }
        return out
    }

    /** True when [selection] obeys every rule above (what the tool checks again). */
    fun valid(selection: Selection): Boolean {
        val f = selection.features
        if (Feature.entries.any { it.id in f && (it.conflicts.any(f::contains) || !f.containsAll(it.requires)) }) return false
        val s = selection.stores
        return s.size <= MAX_STORES && Store.entries.none { it.id in s && it.excludes.any(s::contains) } &&
            s.all { id -> Store.entries.any { it.id == id } }
    }
}
