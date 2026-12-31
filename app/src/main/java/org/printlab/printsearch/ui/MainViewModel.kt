package org.printlab.printsearch.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import org.printlab.printsearch.R
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.printlab.printsearch.data.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val repo = Repository(app, prefs)
    private var job: Job? = null
    private var page = 1
    /** The query that was actually searched: editing the text box must not change "load more" or a re-search. */
    private var submitted = ""

    var query by mutableStateOf("")
    // Unticked sites stay unticked after a restart (PrintSearch 0.6.0).
    var filters by mutableStateOf(Filters(sites = Site.values().toSet() - prefs.disabledSites))
        private set
    var hasSearched by mutableStateOf(false)
        private set
    var pickSite by mutableStateOf(false)
        private set
    /** 3D printing models or laser cutting files (PrintSearch 0.5.0); remembered. */
    var kind by mutableStateOf(if (prefs.laserMode) Kind.LASER else Kind.PRINT)
        private set
    /** The selected sites of the current kind, in display order. */
    val activeSites: List<Site> get() = Site.of(kind).filter { it in filters.sites }
    private fun activeIn(f: Filters): List<Site> = Site.of(kind).filter { it in f.sites }

    // ---- Look: theme and main colour (PrintSearch 0.6.0) ----
    var accent by mutableStateOf(prefs.accent)
        private set
    fun changeAccent(v: String) {
        val n = if (Accent.isHex(v)) v.lowercase() else ""
        prefs.accent = n
        accent = n
    }

    var theme by mutableStateOf(prefs.theme)
        private set
    /** "system", "light" or "dark": the window is recreated by AppCompat, this model survives. */
    fun changeTheme(t: String) {
        if (t == theme) return
        prefs.theme = t
        theme = t
        AppCompatDelegate.setDefaultNightMode(nightModeFor(t))
    }

    // ---- API key of the server (PrintSearch 0.6.0 servers): the phone then searches as the person who made it ----
    var serverKeySet by mutableStateOf(prefs.hasServerKey())
        private set

    /** false = the text cannot be a key (nothing is saved). */
    fun saveServerKey(raw: String): Boolean {
        val k = raw.trim()
        if (k.length !in 8..200 || k.any { it.isWhitespace() || it.isISOControl() }) return false
        viewModelScope.launch {
            withContext(Dispatchers.Default) { prefs.setServerKey(k) }
            repo.clearCache()
            serverKeySet = prefs.hasServerKey()
        }
        return true
    }

    fun removeServerKey() {
        viewModelScope.launch {
            withContext(Dispatchers.Default) { prefs.setServerKey("") }
            repo.clearCache()
            serverKeySet = prefs.hasServerKey()
        }
    }

    fun changeKind(k: Kind) {
        if (k == kind) return
        prefs.laserMode = k == Kind.LASER
        kind = k
        if (hasSearched && submitted.isNotEmpty()) begin(addToHistory = false) // same words, other sites
    }
    var history by mutableStateOf(prefs.history())
        private set
    var historyEnabled by mutableStateOf(prefs.historyEnabled)
        private set
    var mode by mutableStateOf(prefs.mode)
        private set
    var serverUrl by mutableStateOf(prefs.serverUrl.orEmpty())
        private set
    var serverTest by mutableStateOf<String?>(null)   // null = not tested yet, "" = OK, otherwise the error
        private set
    var serverVersion by mutableStateOf<String?>(null)
        private set
    var testing by mutableStateOf(false)
        private set
    val serverConnected = mutableStateMapOf<Site, Boolean>()

    var guideDone by mutableStateOf(prefs.guideDone)
        private set
    fun finishGuide() { prefs.guideDone = true; guideDone = true }

    /** Evaluated in the background (it initialises the Keystore); only shown in Settings. */
    var secureStorage by mutableStateOf(true)
        private set
    var cacheCleared by mutableStateOf(false)
        private set

    private val perSite = mutableStateMapOf<Site, List<Model>>()
    val loading = mutableStateListOf<Site>()
    val errors = mutableStateMapOf<Site, String>()
    val skipped = mutableStateListOf<Site>()
    var batchTotal by mutableStateOf(0)
        private set
    /** Results received (before filtering) by the last batch: 0 = nothing more to load. */
    var lastRaw by mutableStateOf(0)
        private set
    val configured = mutableStateMapOf<Site, Boolean>().apply {
        Site.values().forEach { put(it, prefs.hasToken(it)) }
    }

    init {
        if (mode == SearchMode.SERVER && serverUrl.isNotEmpty()) refreshServerStatus()
        viewModelScope.launch(Dispatchers.Default) {
            Http.client // building it (TLS, trust store) is slow: do it now, off the main thread, so the first search is not
            secureStorage = prefs.secureStorage // also warms the Keystore key
        }
    }

    fun search(text: String = query) {
        val q = text.trim().take(200)
        if (q.isEmpty()) return
        query = q
        submitted = q
        begin(addToHistory = true)
    }

    private fun begin(addToHistory: Boolean) {
        job?.cancel()
        page = 1
        perSite.clear(); errors.clear(); skipped.clear(); loading.clear()
        lastRaw = 0
        hasSearched = true // the search bar moves up
        if (activeSites.isEmpty()) { pickSite = true; return }
        pickSite = false
        if (addToHistory) {
            prefs.addHistory(submitted)
            history = prefs.history()
        }
        run(1)
    }

    fun loadMore() {
        if (loading.isNotEmpty() || submitted.isBlank()) return
        page += 1
        run(page)
    }

    fun goHome() {
        job?.cancel()
        loading.clear(); perSite.clear(); errors.clear(); skipped.clear()
        pickSite = false
        submitted = ""
        hasSearched = false
    }

    private fun run(p: Int) {
        val sites = activeSites.filter { it !in errors.keys && it !in skipped }
        loading.addAll(sites)
        batchTotal = sites.size
        lastRaw = 0
        val q = submitted
        val f = filters
        job = viewModelScope.launch {
            sites.forEach { s ->
                launch {
                    val r = repo.searchSite(s, q, p, f)
                    loading.remove(s)
                    when (r) {
                        is SiteResult.Ok -> {
                            lastRaw += r.items.size
                            val old = perSite[s].orEmpty()
                            val seen = old.map { it.id }.toSet()
                            perSite[s] = old + r.items.filter { it.id !in seen }
                        }
                        is SiteResult.Err -> errors[s] = r.message
                        is SiteResult.Skipped -> if (s !in skipped) skipped.add(s)
                    }
                }
            }
        }
    }

    val canLoadMore: Boolean get() = hasSearched && loading.isEmpty() && lastRaw > 0

    fun updateFilters(f: Filters) {
        val rerun = activeIn(f) != activeSites || f.perSite != filters.perSite
        if (f.sites != filters.sites) prefs.disabledSites = Site.values().filter { it !in f.sites }.toSet()
        filters = f
        if (rerun && hasSearched && submitted.isNotEmpty()) begin(addToHistory = false)
    }

    // Same rules as `keep` in search.rs: an unknown value never excludes a model.
    private fun passes(m: Model): Boolean {
        val f = filters
        val paid = (m.price ?: 0.0) > 0.0
        when (f.price) {
            PriceFilter.FREE -> if (paid) return false
            PriceFilter.PAID -> if (!paid) return false
            PriceFilter.ALL -> {}
        }
        if (m.likes != null && m.likes < f.minLikes) return false
        if (m.downloads != null && m.downloads < f.minDownloads) return false
        return true
    }

    /** Interleaved by site, filtered and sorted; recomputed only when its inputs change. */
    val results: List<Model> by derivedStateOf { visible() }

    private fun visible(): List<Model> {
        val lists = activeSites.mapNotNull { perSite[it] }.map { l -> l.filter(::passes) }
        val merged = ArrayList<Model>()
        var i = 0
        while (lists.any { i < it.size }) {
            lists.forEach { if (i < it.size) merged.add(it[i]) }
            i++
        }
        return when (filters.sort) {
            Sort.RELEVANCE -> merged
            Sort.LIKES -> merged.sortedByDescending { it.likes ?: 0 }
            Sort.DOWNLOADS -> merged.sortedByDescending { it.downloads ?: 0 }
        }
    }

    fun saveToken(site: Site, value: String) {
        viewModelScope.launch {
            withContext(Dispatchers.Default) { prefs.setToken(site, value) }
            repo.clearCache()
            configured[site] = prefs.hasToken(site)
            if (configured[site] == true) skipped.removeAll { it.credentials == site.credentials }
        }
    }

    fun changeMode(m: SearchMode) {
        if (m == mode) return
        prefs.mode = m
        mode = m
        if (m == SearchMode.SERVER && serverUrl.isNotEmpty()) refreshServerStatus()
        if (hasSearched && submitted.isNotEmpty()) begin(addToHistory = false)
    }

    fun saveServerUrl(raw: String): Boolean {
        val n = if (raw.isBlank()) "" else ServerSearch.normalize(raw) ?: return false
        prefs.serverUrl = n
        serverUrl = n
        serverTest = null
        serverConnected.clear()
        repo.clearCache()
        return true
    }

    fun refreshServerStatus() {
        viewModelScope.launch {
            try {
                val st = repo.serverStatus()
                serverVersion = st.version
                serverConnected.clear(); serverConnected.putAll(st.connected)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { /* best effort: the test button shows errors */ }
        }
    }

    fun testServer() {
        testing = true
        serverTest = null
        viewModelScope.launch {
            try {
                val st = repo.serverStatus()
                serverVersion = st.version
                serverConnected.clear(); serverConnected.putAll(st.connected)
                serverTest = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                serverTest = prefs.scrub(e.message ?: e.javaClass.simpleName)
            }
            testing = false
        }
    }

    fun changeHistoryEnabled(v: Boolean) {
        prefs.historyEnabled = v
        historyEnabled = v
        if (!v) clearHistory()
    }

    fun removeHistory(q: String) { prefs.removeHistory(q); history = prefs.history() }

    fun resetExport() { exportResult = null; settingsExport = null; importMessage = null }

    fun clearCache() { repo.clearCache(); cacheCleared = true }

    fun clearHistory() { prefs.clearHistory(); history = emptyList() }

    // ---- Library: favorites and collections, stored on the phone (library.json) ----

    private val libStore = LibraryStore(app.filesDir)
    var library by mutableStateOf(LibraryData(), referentialEqualityPolicy())
        private set
    /** null = nothing exported yet, "" = done, otherwise the error. */
    var exportResult by mutableStateOf<String?>(null)
        private set
    // Changes are applied to the state at once, in click order; writing to disk is conflated and off the main thread.
    private val saves = Channel<LibraryData>(Channel.CONFLATED)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = libStore.load()
            withContext(Dispatchers.Main) { if (library.models.isEmpty() && library.collections.isEmpty()) library = loaded }
            for (data in saves) {
                try { libStore.save(data) } catch (e: Exception) { /* disk full: the in-memory library stays usable */ }
            }
        }
    }

    private fun commit(d: LibraryData) {
        if (d !== library) { library = d; saves.trySend(d) }
    }

    fun isFavorite(m: Model) = library.isFavorite(Saved.keyOf(m.site, m.id))
    fun toggleFavorite(m: Model) = commit(library.toggleFavorite(m, System.currentTimeMillis()))
    fun toggleInCollection(name: String, m: Model, on: Boolean) =
        commit(library.setInCollection(name, m, on, System.currentTimeMillis()))

    /** Creates a collection (and puts [add] in it when given). */
    fun createCollection(name: String, add: Model? = null): NameResult {
        val (d, r) = library.createCollection(name)
        if (r == NameResult.OK) {
            commit(d)
            if (add != null) toggleInCollection(name.trim().take(LibraryData.MAX_NAME), add, true)
        }
        return r
    }

    fun renameCollection(old: String, name: String): NameResult {
        val (d, r) = library.renameCollection(old, name)
        if (r == NameResult.OK) commit(d)
        return r
    }

    fun deleteCollection(name: String) = commit(library.deleteCollection(name))
    fun removeFromFavorites(key: String) = commit(library.removeFromFavorites(key))
    fun removeFromCollection(name: String, key: String) = commit(library.removeFromCollection(name, key))

    /** Writes the whole library as JSON to a file chosen by the user (system file picker, no permission needed). */
    fun exportLibrary(uri: Uri) {
        val text = library.toJson().toString(2)
        viewModelScope.launch { exportResult = writeText(uri, text) }
    }

    /** null = nothing exported yet, "" = done, otherwise the error. */
    var settingsExport by mutableStateOf<String?>(null)
        private set

    /**
     * Exports the app settings as JSON in the same format as the desktop app's *Export the settings* (format 2), so that
     * PrintSearch on a computer can import the favorites and collections, the language and the history setting, and this
     * app can import the file back. Keys and the search history are never exported; the library only when asked. What only
     * this phone knows (search mode, server address, laser mode) goes in an `android` object that the desktop app ignores.
     */
    fun exportSettings(uri: Uri, includeLibrary: Boolean, language: String) {
        val app = getApplication<Application>()
        val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull().orEmpty()
        val ui = JSONObject().put("search_history_enabled", historyEnabled)
        if (language.isNotEmpty()) ui.put("language", language)
        val o = JSONObject()
            .put("printsearch_settings", SettingsImport.SUPPORTED_FORMAT)
            .put("app", "PrintSearch for Android").put("app_version", version)
            .put("exported_at", java.time.Instant.now().toString())
            .put("includes", JSONObject().put("tokens", false).put("library", includeLibrary))
            .put("notes", JSONArray(listOf(
                "No password is ever exported.", "The search history is not exported.", "The connection tokens are not included.",
            )))
            .put("connected_sites", JSONArray(Site.PRINT.filter { configured[it] == true }.map { it.slug }))
            .put("ui", ui)
            .put("android", JSONObject().put("mode", mode.name).put("server_url", serverUrl.ifEmpty { null }).put("laser_mode", kind == Kind.LASER))
        if (includeLibrary) o.put("library", library.toJson())
        val text = o.toString(2)
        viewModelScope.launch { settingsExport = writeText(uri, text) }
    }

    // ---- Import of a settings file ----

    /** What the person is asked to confirm before anything changes. */
    class ImportPreview(
        val fileName: String, val connections: List<Site>, val report: MergeReport?,
        val interfaceChanges: Boolean, val notes: List<String>,
    )

    enum class Tone { OK, INFO, ERROR }
    class Message(val text: String, val tone: Tone)

    var importPreview by mutableStateOf<ImportPreview?>(null)
        private set
    var importMessage by mutableStateOf<Message?>(null)
        private set
    private var importPlan: SettingsImport.Plan? = null

    private fun msg(id: Int, vararg args: Any) = getApplication<Application>().getString(id, *args)

    private fun readFile(uri: Uri): Pair<String, String> {
        val cr = getApplication<Application>().contentResolver
        val name = runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: "settings.json"
        val bytes = cr.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > SettingsImport.MAX_FILE_BYTES) throw SettingsImport.TooBig()
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: throw java.io.IOException("cannot open the file")
        return name to String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
    }

    /** Reads and checks a settings file, then shows what it would do: nothing is changed yet. */
    fun prepareImport(uri: Uri, withTokens: Boolean, withLibrary: Boolean) {
        importMessage = null
        importPreview = null
        importPlan = null
        viewModelScope.launch {
            importMessage = try {
                val (name, content) = withContext(Dispatchers.IO) { readFile(uri) }
                val file = try { JSONObject(content) } catch (e: JSONException) { throw SettingsImport.Failure(msg(R.string.import_bad_file)) }
                val plan = SettingsImport.parse(file, withTokens, withLibrary)
                val report = plan.library?.let { library.merge(it, System.currentTimeMillis()).second }
                if (plan.tokens.isEmpty() && (report == null || report.isEmpty) && !plan.hasInterface) {
                    Message(msg(R.string.import_nothing) + (plan.notes.firstOrNull()?.let { " $it" } ?: ""), Tone.INFO)
                } else {
                    importPlan = plan
                    importPreview = ImportPreview(name, plan.tokens.map { it.first }, report, plan.hasInterface, plan.notes)
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SettingsImport.TooBig) {
                Message(msg(R.string.import_too_big), Tone.ERROR)
            } catch (e: Exception) {
                Message(msg(R.string.import_failed, prefs.scrub(e.message ?: e.javaClass.simpleName)), Tone.ERROR)
            }
        }
    }

    fun cancelImport() { importPlan = null; importPreview = null }

    /** Applies the checked plan. The language goes last: changing it recreates the screen. */
    fun confirmImport() {
        val plan = importPlan ?: return
        importPlan = null
        importPreview = null
        viewModelScope.launch {
            importMessage = try {
                if (plan.tokens.isNotEmpty()) {
                    withContext(Dispatchers.Default) { plan.tokens.forEach { (site, token) -> prefs.setToken(site, token) } }
                    plan.tokens.forEach { (site, _) ->
                        configured[site] = prefs.hasToken(site)
                        skipped.removeAll { it.credentials == site.credentials }
                    }
                    repo.clearCache()
                }
                plan.library?.let { commit(library.merge(it, System.currentTimeMillis()).first) }
                plan.historyEnabled?.let { changeHistoryEnabled(it) }
                plan.serverUrl?.let { prefs.serverUrl = it; serverUrl = it; serverTest = null; serverConnected.clear(); repo.clearCache() }
                plan.mode?.let { changeMode(it) }
                plan.laser?.let { changeKind(if (it) Kind.LASER else Kind.PRINT) }
                Message(msg(R.string.import_done), Tone.OK).also {
                    plan.language?.let { lang -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Message(msg(R.string.import_failed, prefs.scrub(e.message ?: e.javaClass.simpleName)), Tone.ERROR)
            }
        }
    }

    private suspend fun writeText(uri: Uri, text: String): String = try {
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
                ?: throw java.io.IOException("cannot open the file")
        }
        ""
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) { e.message ?: e.javaClass.simpleName }
}
