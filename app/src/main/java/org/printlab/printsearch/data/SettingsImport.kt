package org.printlab.printsearch.data

import org.json.JSONObject

/**
 * Import of a settings file (PrintSearch 0.5.0): the one written by the desktop app's *Export the settings* or by this
 * app's. The file is untrusted input (it may have been edited by hand, come from another version or from someone else),
 * so only what a person may safely set for themselves is taken, every value is checked, and anything unusable is
 * skipped and reported:
 *  - the connection keys, only for the sites this app uses (Thingiverse, Cults, MyMiniFactory), checked like a key typed
 *    in the settings;
 *  - the favorites and collections, ADDED to the library (see [LibraryData.merge]);
 *  - the interface settings (language, history on/off, search mode, server address, laser mode).
 * What belongs to the whole desktop application (network access, accounts, search browser) is never imported.
 */
object SettingsImport {
    /** Newest format of the file that this version can read (`printsearch_settings` in the file). */
    const val SUPPORTED_FORMAT = 2L
    /** Larger than any real export (10,000 models at most), small enough not to exhaust memory. */
    const val MAX_FILE_BYTES = 16 * 1024 * 1024

    /** The file cannot be used; the message says why. */
    class Failure(message: String) : Exception(message)
    class TooBig : Exception()

    class Plan(
        val tokens: List<Pair<Site, String>>,
        /** The `library` object of the file, to give to [LibraryData.merge] */
        val library: JSONObject?,
        val language: String?,
        val historyEnabled: Boolean?,
        val mode: SearchMode?,
        val serverUrl: String?,
        val laser: Boolean?,
        /** Things the person should know: what was ignored and why */
        val notes: List<String>,
    ) {
        val hasInterface: Boolean
            get() = language != null || historyEnabled != null || mode != null || serverUrl != null || laser != null
    }

    private fun appSite(slug: String): Site? = when (slug) {
        "thingiverse" -> Site.THINGIVERSE
        "cults3d" -> Site.CULTS
        "myminifactory" -> Site.MYMINIFACTORY
        else -> null
    }

    /** `tokens` / `library`: what the person chose to import (the interface settings come with it). */
    fun parse(file: JSONObject, wantTokens: Boolean, wantLibrary: Boolean): Plan {
        val format = (file.opt("printsearch_settings") as? Number)?.toLong()?.takeIf { it >= 1 }
            ?: throw Failure("this is not a PrintSearch settings file (one written by Export in the settings)")
        if (format > SUPPORTED_FORMAT) {
            throw Failure("this file was written by a newer PrintSearch (format $format): update the app, then try again")
        }
        val notes = mutableListOf<String>()

        val tokens = mutableListOf<Pair<Site, String>>()
        if (wantTokens) {
            val map = file.optJSONObject("tokens")
            if (map != null) {
                for (slug in map.keys().asSequence().toList().sorted()) {
                    val why = checkToken(slug, map.opt(slug), tokens)
                    if (why != null) notes.add("connection \"$slug\" ignored: $why")
                }
            } else if (file.has("connected_sites")) {
                notes.add("the file lists the connected sites but holds no token (it was exported without them): no connection restored")
            }
        }

        var library: JSONObject? = null
        if (wantLibrary) {
            when (val l = file.opt("library")) {
                is JSONObject -> library = l
                null -> notes.add("the file holds no library (it was exported without it)")
                else -> notes.add("the library of the file is not valid: ignored")
            }
        }

        val ui = file.optJSONObject("ui")
        val language = (ui?.opt("language") as? String)?.takeIf { it in listOf("en", "fr", "de") }
        val history = ui?.opt("search_history_enabled") as? Boolean

        // Settings that only this app writes (the desktop app ignores them).
        val android = file.optJSONObject("android")
        val mode = (android?.opt("mode") as? String)?.let { runCatching { SearchMode.valueOf(it) }.getOrNull() }
        val serverUrl = (android?.opt("server_url") as? String)?.takeIf { it.isNotBlank() }?.let { raw ->
            ServerSearch.normalize(raw) ?: run { notes.add("the server address of the file is not valid: ignored"); null }
        }
        val laser = android?.opt("laser_mode") as? Boolean

        if (file.has("server")) {
            notes.add("the settings of the whole application (network access, accounts, search browser) are never imported")
        }
        return Plan(tokens, library, language, history, mode, serverUrl, laser, notes)
    }

    /** Adds the key to [out] and returns null, or returns why it was refused. */
    private fun checkToken(slug: String, value: Any?, out: MutableList<Pair<Site, String>>): String? {
        if (Site.fromSlug(slug) == null) return "unknown site"
        val site = appSite(slug)
            ?: return if (slug == "printables" || slug == "makerworld") "this app does not use a connection for this site"
            else "this site is searched without a connection"
        val token = (value as? String)?.trim() ?: return "not a text"
        if (token.isEmpty() || token.length > 4096 || token.any { it.isISOControl() }) return "empty or invalid"
        if (site == Site.CULTS && Cults.splitCredentials(token) == null) return "a Cults connection is \"username:key\""
        out.add(site to token)
        return null
    }
}
