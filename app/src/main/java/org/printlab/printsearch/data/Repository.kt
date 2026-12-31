package org.printlab.printsearch.data

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class Repository(ctx: Context, private val prefs: Prefs) {
    private val server = ServerSearch(prefs)
    private val providers: Map<Site, Provider> = mapOf(
        Site.THINGIVERSE to Thingiverse(ctx.applicationContext),
        Site.PRINTABLES to Printables(),
        Site.MAKERWORLD to WebSite.makerWorld(ctx.applicationContext),
        Site.THANGS to WebSite.thangs(ctx.applicationContext),
        Site.CULTS to Cults(),
        Site.MYMINIFACTORY to MyMiniFactory(),
        Site.MAKERWORLD_LASER to WebSite.makerWorldLaser(ctx.applicationContext),
        Site.ATOMM to WebSite.atomm(ctx.applicationContext),
        Site.CULTS_LASER to Cults(laser = true),
    )

    // Short-lived cache (10 min, 60 entries), like the desktop app: toggling a site or a filter
    // re-runs the search without hitting the sites (or a WebView) again.
    private class Entry(val at: Long, val items: List<Model>)

    private val cache = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) = size > 60
    }

    fun clearCache() = synchronized(cache) { cache.clear() }

    suspend fun serverStatus(): ServerStatus = server.status()

    suspend fun searchSite(site: Site, q: String, page: Int, f: Filters): SiteResult {
        val serverMode = prefs.mode == SearchMode.SERVER
        // Keystore: never on the main thread
        val token = withContext(Dispatchers.IO) { prefs.token(site) }
        val apiKey = if (serverMode) withContext(Dispatchers.IO) { prefs.serverKey() } else null
        // In server mode the keys live on the server, not on the phone.
        if (!serverMode && site.needsKey && token == null) return SiteResult.Skipped(site)

        val key = listOf(
            prefs.mode, if (serverMode) "${prefs.serverUrl}|${apiKey != null}" else "",
            site, q.lowercase(), page, f.perSite,
        ).joinToString("|")
        synchronized(cache) { cache[key] }
            ?.takeIf { SystemClock.elapsedRealtime() - it.at < TTL_MS }
            ?.let { return SiteResult.Ok(site, it.items) }

        return try {
            val raw = if (serverMode) server.search(site, q, page, f, apiKey)
            else providers.getValue(site).search(q, page, f.perSite, token)
            val items = raw.mapNotNull { it.sanitized(allowCleartext = serverMode) }.distinctBy { it.id }
            if (items.isNotEmpty()) synchronized(cache) { cache[key] = Entry(SystemClock.elapsedRealtime(), items) }
            SiteResult.Ok(site, items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SkippedException) {
            SiteResult.Skipped(site)
        } catch (e: Exception) {
            SiteResult.Err(site, prefs.scrub(friendly(e)))
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is UnknownHostException, is ConnectException -> "Cannot reach the site or server (check your connection)"
        is SocketTimeoutException, is InterruptedIOException -> "Timed out"
        is SSLException -> "Secure connection failed"
        else -> e.message ?: e.javaClass.simpleName
    }

    private companion object { const val TTL_MS = 10 * 60 * 1000L }
}
