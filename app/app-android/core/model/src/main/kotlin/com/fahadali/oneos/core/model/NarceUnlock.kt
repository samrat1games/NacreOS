package com.fahadali.oneos.core.model

/**
 * What NarceOS's Restore screen asks for before it can start the iPhone18,2 image: Apple's IPSW,
 * and optionally a SEP key and a SEP password file. The IPSW is the only required file; SEP is
 * offered for owners who have one and can be left empty.
 *
 * The screen keeps the paths and the key in the app's [PREF_FILE] preferences and
 * [OneiosChoices.narce]; the rules live here so the screen, the Make iOS image flow and the tests
 * agree. Nothing is sent anywhere: the files stay on the phone.
 */
object NarceUnlock {
    /** The preferences the NarceOS screens share (the app's "narce" file). */
    const val PREF_FILE = "narce"
    const val KEY_IPSW_PATH = "ipsw_path"
    const val KEY_IPSW_NAME = "ipsw_name"
    const val KEY_SEP_KEY = "sep_key"
    const val KEY_SEP_FILE_PATH = "sep_file_path"
    const val KEY_SEP_FILE_NAME = "sep_file_name"
    const val KEY_TEMP_ROOT = "temp_root"

    /** The restore target: any iPhone18,2 build, with any iOS version Apple signed for it. */
    const val TARGET_NAME = "iPhone18,2"
    const val TARGET_IDENTIFIER = "iPhone18,2"

    const val IPSW_SUFFIX = ".ipsw"
    const val SEP_SUFFIX = ".sep"
    const val SEPKEY_SUFFIX = ".sepkey"
    /** The older `.sap` spelling is still read, so a file picked before the rename keeps working. */
    const val LEGACY_SAP_SUFFIX = ".sap"
    const val LEGACY_SAPKEY_SUFFIX = ".sapkey"

    /** A SEP key is an opaque string; this only rules out an obviously mistyped one. */
    const val MIN_KEY_LENGTH = 8

    /** One of the Restore screen's rows. Only [IPSW] is required. */
    enum class Part(val id: String, val label: String) {
        IPSW("ipsw", "IPSW"),
        SEP_KEY("sep-key", "SEP key"),
        SEP_PASSWORD("sep-password", "SEP password file"),
    }

    /**
     * What the screen has. Null or blank means "not chosen"; [problem] says what is wrong. A
     * blank SEP is not a problem: [ready] only needs a readable `.ipsw`.
     */
    data class Inputs(
        val ipswPath: String? = null,
        val sepKey: String? = null,
        val sepPasswordPath: String? = null,
    ) {
        /** The IPSW is set and the optional SEP values are either empty or valid. */
        val ready: Boolean get() = problem() == null

        /** The required row with nothing chosen yet; SEP rows never count as missing. */
        fun missing(): List<Part> = if (ipswPath.isNullOrBlank()) listOf(Part.IPSW) else emptyList()

        /** The one line the screen shows under the rows: null when ready, else the first problem. */
        fun problem(): String? = ipswProblem(ipswPath) ?: keyProblem(sepKey) ?: sepFileProblem(sepPasswordPath)

        /** The Restore files row's second line. */
        fun summary(): String {
            val problem = problem()
            if (problem != null) return problem
            val key = !sepKey.isNullOrBlank()
            val file = !sepPasswordPath.isNullOrBlank()
            return when {
                key && file -> "IPSW and SEP: ready"
                key -> "IPSW ready · SEP key set (password optional)"
                file -> "IPSW ready · SEP password set (key optional)"
                else -> "IPSW ready · SEP optional"
            }
        }
    }

    /** The IPSW problem, in the order the screen shows the row. */
    fun ipswProblem(path: String?): String? = when {
        path.isNullOrBlank() -> "Choose an iPhone18,2 IPSW."
        !path.endsWith(IPSW_SUFFIX, ignoreCase = true) -> "The IPSW must be an .ipsw file."
        else -> null
    }

    /** The first problem with an optional [key]; null when it is blank or can be used. */
    fun keyProblem(key: String?): String? {
        val k = key?.trim().orEmpty()
        if (k.isEmpty()) return null
        return when {
            k.length < MIN_KEY_LENGTH -> "The SEP key is too short (at least $MIN_KEY_LENGTH characters)."
            k.any { it.isWhitespace() } -> "The SEP key cannot contain spaces."
            else -> null
        }
    }

    /** The optional SEP password file: blank is fine, a chosen file must be a SEP file. */
    fun sepFileProblem(path: String?): String? = when {
        path.isNullOrBlank() -> null
        !isSepFile(path) -> "The SEP password file must end in .sep (or .sepkey)."
        else -> null
    }

    /** The key without the spaces the user typed around it; null when there is none. */
    fun normaliseKey(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    /** A SEP password file: `.sep` or `.sepkey`; the older `.sap`/`.sapkey` keep working. */
    fun isSepFile(path: String): Boolean = listOf(SEP_SUFFIX, SEPKEY_SUFFIX, LEGACY_SAP_SUFFIX, LEGACY_SAPKEY_SUFFIX)
        .any { path.endsWith(it, ignoreCase = true) }

    /** The key as the screen shows it: never the whole secret. */
    fun maskedKey(key: String?): String? {
        val k = key?.trim().orEmpty()
        return when {
            k.isEmpty() -> null
            k.length <= 8 -> "set (${k.length} characters)"
            else -> "${k.take(4)}…${k.takeLast(4)}"
        }
    }
}
