package org.printlab.printsearch.ui

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.printlab.printsearch.data.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val repo = Repository(app, prefs)
    private var job: Job? = null
    private var page = 1

    var query by mutableStateOf("")
    var filters by mutableStateOf(Filters())
        private set
    var hasSearched by mutableStateOf(false)
        private set
    var pickSite by mutableStateOf(false)
        private set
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
        job?.cancel()
        page = 1
        perSite.clear(); errors.clear(); skipped.clear(); loading.clear()
        lastRaw = 0
        hasSearched = true // the search bar moves up
        if (filters.sites.isEmpty()) { pickSite = true; return }
        pickSite = false
        prefs.addHistory(q)
        history = prefs.history()
        run(1)
    }

    fun loadMore() {
        if (loading.isNotEmpty() || query.isBlank()) return
        page += 1
        run(page)
    }

    fun goHome() {
        job?.cancel()
        loading.clear(); perSite.clear(); errors.clear(); skipped.clear()
        pickSite = false
        hasSearched = false
    }

    private fun run(p: Int) {
        val sites = filters.sites.filter { it !in errors.keys && it !in skipped }
        loading.addAll(sites)
        batchTotal = sites.size
        lastRaw = 0
        val q = query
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
        val rerun = f.sites != filters.sites || f.perSite != filters.perSite
        filters = f
        if (rerun && hasSearched) search()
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
        val lists = filters.sites.mapNotNull { perSite[it] }.map { l -> l.filter(::passes) }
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
            if (configured[site] == true) skipped.remove(site)
        }
    }

    fun changeMode(m: SearchMode) {
        if (m == mode) return
        prefs.mode = m
        mode = m
        if (m == SearchMode.SERVER && serverUrl.isNotEmpty()) refreshServerStatus()
        if (hasSearched) search()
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

    fun clearCache() { repo.clearCache(); cacheCleared = true }

    fun clearHistory() { prefs.clearHistory(); history = emptyList() }
}
