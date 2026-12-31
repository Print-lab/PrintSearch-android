package org.printlab.printsearch.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.IOException

/** The server answered, but has no API key for this site: not a failure, the site is just not searched. */
class SkippedException : IOException("API key not configured on the server")

class ServerStatus(val version: String?, val connected: Map<Site, Boolean>)

/**
 * Server mode: asks a running PrintSearch server (GET /api/search, see src/server.rs) to search.
 * The server owns the keys, the browser and the cache. Remote clients are limited to searching.
 *
 * Contract (from server.rs): query parameters q, sites (comma-separated site keys), limit (1..100),
 * page, and optionally price (all|free|paid), sort (relevance|likes|downloads), min_likes, min_downloads.
 * Any other value is rejected with HTTP 400, which is why only q, sites, limit and page are sent:
 * filtering and sorting are done on the phone so that changing a filter never needs a new request.
 * Answer: { results: [Model], errors: {site: message}, raw: n, skipped: [site] }.
 */
class ServerSearch(private val prefs: Prefs) {

    private fun base(): HttpUrl {
        val s = prefs.serverUrl ?: throw IOException("No server address set (Settings)")
        val u = s.toHttpUrlOrNull() ?: throw IOException("Invalid server address")
        if (!u.isHttps && !isLocalHost(u.host)) throw IOException("Use https:// for a server outside your local network")
        return u
    }

    private fun explain(e: HttpException, hadKey: Boolean = false): IOException = when (e.code) {
        401 -> if (hadKey) {
            IOException("HTTP 401: the server refused the API key. Create a new one on the computer (Settings → API key and MCP) and enter it again here.")
        } else {
            IOException(
                "HTTP 401: sign-in required. Create an API key on the computer (Settings → API key and MCP, PrintSearch 0.6 or later) " +
                    "and enter it in this app, or let an administrator allow the network to search without an account."
            )
        }
        403 -> IOException(
            "HTTP 403: the server refused the request. On the server, turn on Settings → Network access " +
                "(or set PRINTSEARCH_BIND and PRINTSEARCH_ALLOWED_HOSTS)" +
                if (hadKey) "." else "; if it has accounts, create an API key (Settings → API key and MCP) and enter it in this app."
        )
        400 -> IOException("HTTP 400: the server rejected the request (is it a compatible PrintSearch version?)")
        else -> e
    }

    /** GET /api/status: version and which sites have a key on the server. */
    suspend fun status(): ServerStatus {
        val body = try {
            Http.get(base().newBuilder().addPathSegments("api/status").build())
        } catch (e: HttpException) { throw explain(e) }
        val o = try { JSONObject(body) } catch (e: Exception) { throw IOException("This does not look like a PrintSearch server") }
        val connected = Site.PRINT.mapNotNull { s -> if (o.has(s.slug)) s to o.optBoolean(s.slug) else null }.toMap()
        return ServerStatus(o.str("version"), connected)
    }

    /** [apiKey]: key of a 0.6.0 server, sent as `Authorization: Bearer` so that the phone searches as that person. */
    suspend fun search(site: Site, q: String, page: Int, f: Filters, apiKey: String? = null): List<Model> {
        val url = base().newBuilder().addPathSegments("api/search")
            .addQueryParameter("q", q)
            .addQueryParameter("sites", site.slug) // one site per request, like the web interface
            .addQueryParameter("limit", f.perSite.coerceIn(1, 100).toString())
            .addQueryParameter("page", page.toString())
            .build()
        val headers = if (apiKey != null) mapOf("Authorization" to "Bearer $apiKey") else emptyMap()
        val body = try { Http.get(url, headers) } catch (e: HttpException) { throw explain(e, hadKey = apiKey != null) }
        val root = try { JSONObject(body) } catch (e: Exception) { throw IOException("Unexpected server response") }

        // The server reports a site's failure inside a normal answer: show it instead of "no results".
        root.optJSONObject("errors")?.str(site.slug)?.let { throw IOException(it) }
        root.optJSONArray("skipped")?.let { a ->
            if ((0 until a.length()).any { a.optString(it) == site.slug }) throw SkippedException()
        }
        val results = root.optJSONArray("results") ?: throw IOException("Unexpected server response")
        return results.objects().map { o ->
            Model(
                site = site,
                id = o.opt("id")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: o.str("url").orEmpty(),
                title = o.str("title").orEmpty(),
                author = o.str("author").orEmpty(),
                thumb = o.str("thumbnail"),
                url = o.str("url").orEmpty(),
                likes = o.int("likes"),
                downloads = o.int("downloads"),
                price = o.dbl("price"),
            )
        }
    }

    companion object {
        const val DEFAULT_PORT = 8787 // fixed on the server (the Thingiverse OAuth redirect depends on it)

        /**
         * "192.168.1.20" -> "http://192.168.1.20:8787" (the server's port is fixed, so it can be omitted);
         * null when invalid. Plain http is only accepted for local-network servers.
         */
        fun normalize(raw: String): String? {
            var s = raw.trim().trimEnd('/')
            if (s.isEmpty()) return null
            if (!s.contains("://")) s = "http://$s"
            var u = s.toHttpUrlOrNull() ?: return null
            if (!u.isHttps && !hasExplicitPort(s)) u = u.newBuilder().port(DEFAULT_PORT).build()
            if (!u.isHttps && !isLocalHost(u.host)) return null
            return u.toString().trimEnd('/')
        }

        private fun hasExplicitPort(url: String): Boolean {
            val authority = url.substringAfter("://").substringBefore('/')
            return if (authority.startsWith("[")) authority.contains("]:") else authority.contains(':')
        }

        /** localhost, *.local, single-label names and private/loopback/link-local/CGNAT ranges. */
        fun isLocalHost(h: String): Boolean {
            val host = h.lowercase()
            if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa")) return true
            if (!host.contains('.') && !host.contains(':')) return true
            val p = host.split('.')
            if (p.size == 4 && p.all { it.toIntOrNull() in 0..255 }) {
                val a = p[0].toInt()
                val b = p[1].toInt()
                return a == 10 || a == 127 || (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
                    (a == 169 && b == 254) || (a == 100 && b in 64..127)
            }
            if (host.contains(':')) return host == "::1" || host.startsWith("fe80") || host.startsWith("fc") || host.startsWith("fd")
            return false
        }
    }
}
