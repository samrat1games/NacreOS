package com.fahadali.oneos.core.model

/**
 * The three things NarceOS's Restore screen asks for before it can start iOS: the owner's IPSW,
 * the SAP key, and the SAP password file (a `.sap` file with the password).
 *
 * The screen keeps them in the app's [PREF_FILE] preferences and [OneiosChoices.narce]; the rules
 * live here so the screen, the Make iOS image flow and the tests agree. Nothing is sent anywhere:
 * the files stay on the phone.
 */
object NarceUnlock {
    /** The preferences the NarceOS screens share (the app's "narce" file). */
    const val PREF_FILE = "narce"
    const val KEY_IPSW_PATH = "ipsw_path"
    const val KEY_IPSW_NAME = "ipsw_name"
    const val KEY_SAP_KEY = "sap_key"
    const val KEY_SAP_FILE_PATH = "sap_file_path"
    const val KEY_SAP_FILE_NAME = "sap_file_name"
    const val KEY_TEMP_ROOT = "temp_root"

    const val IPSW_SUFFIX = ".ipsw"
    const val SAP_SUFFIX = ".sap"
    const val SAPKEY_SUFFIX = ".sapkey"

    /** A SAP key is an opaque string; this only rules out an empty or obviously mistyped one. */
    const val MIN_KEY_LENGTH = 8

    /** One of the three files the Restore screen asks for. */
    enum class Part(val id: String, val label: String) {
        IPSW("ipsw", "IPSW"),
        SAP_KEY("sap-key", "SAP key"),
        SAP_PASSWORD("sap-password", "SAP password file"),
    }

    /**
     * What the screen has. Null or blank means "not chosen"; [problem] says what is missing or wrong
     * in the order the screen shows the rows.
     */
    data class Inputs(
        val ipswPath: String? = null,
        val sapKey: String? = null,
        val sapPasswordPath: String? = null,
    ) {
        /** All three are set and look right: Reboot into iOS may start. */
        val ready: Boolean get() = problem() == null

        /** The rows with nothing chosen yet. */
        fun missing(): List<Part> = Part.entries.filterNot { part ->
            when (part) {
                Part.IPSW -> !ipswPath.isNullOrBlank()
                Part.SAP_KEY -> !sapKey.isNullOrBlank()
                Part.SAP_PASSWORD -> !sapPasswordPath.isNullOrBlank()
            }
        }

        /** The one line the screen shows under the rows: null when ready, else the first problem. */
        fun problem(): String? = when {
            ipswPath.isNullOrBlank() -> "Choose Apple's iOS 27 IPSW."
            !ipswPath.endsWith(IPSW_SUFFIX, ignoreCase = true) -> "The IPSW must be an .ipsw file."
            else -> keyProblem(sapKey) ?: when {
                sapPasswordPath.isNullOrBlank() -> "Choose the SAP password file."
                !isSapFile(sapPasswordPath) -> "The SAP password file must end in .sap."
                else -> null
            }
        }

        /** "IPSW, SAP key and SAP password file: ready" or "2 of 3 set · missing SAP key". */
        fun summary(): String {
            val missing = missing()
            if (missing.isEmpty()) return problem() ?: "IPSW, SAP key and SAP password file: ready"
            return "${3 - missing.size} of 3 set · missing ${missing.joinToString { it.label }}"
        }
    }

    /** The first problem with [key]; null when it can be used. */
    fun keyProblem(key: String?): String? {
        val k = key?.trim().orEmpty()
        return when {
            k.isEmpty() -> "Enter the SAP key."
            k.length < MIN_KEY_LENGTH -> "The SAP key is too short (at least $MIN_KEY_LENGTH characters)."
            k.any { it.isWhitespace() } -> "The SAP key cannot contain spaces."
            else -> null
        }
    }

    /** The key without the spaces the user typed around it; null when there is none. */
    fun normaliseKey(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    /** A SAP password file: the `.sap` file the Restore screen asks for (the older `.sapkey` too). */
    fun isSapFile(path: String): Boolean =
        path.endsWith(SAP_SUFFIX, ignoreCase = true) || path.endsWith(SAPKEY_SUFFIX, ignoreCase = true)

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
