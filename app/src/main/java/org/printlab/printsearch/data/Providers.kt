package org.printlab.printsearch.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.IOException

/** Ports of the desktop providers (src/providers, one file per site): same endpoints, queries and field names. */
interface Provider {
    val site: Site
    /** `page` starts at 1, `limit` = results per page. */
    suspend fun search(q: String, page: Int, limit: Int, token: String?): List<Model>
}

private fun String.gql() = replace("§", "$")

internal fun JSONObject.dbl(k: String): Double? =
    if (has(k) && !isNull(k)) opt(k).let { v -> if (v is Number) v.toDouble() else null } else null

/** Identifier as text: "" when missing or JSON null (opt().toString() would give "null"). */
internal fun JSONObject.idStr(k: String): String = if (has(k) && !isNull(k)) opt(k)?.toString().orEmpty() else ""

internal fun JSONObject.lng(k: String): Int? =
    if (has(k) && !isNull(k)) opt(k).let { v -> if (v is Number) v.toInt() else null } else null

/** Value of the first existing non-empty string among several key paths (like first_text in Rust). */
internal fun JSONObject.firstText(vararg paths: List<String>): String? {
    for (p in paths) {
        var cur: Any? = this
        for (k in p) { cur = (cur as? JSONObject)?.opt(k) ?: break }
        if (cur is String && cur.isNotEmpty()) return cur
    }
    return null
}

/** Reads the status and maps the sites' own refusal codes to messages like the desktop app. */
private suspend fun <T> withAuthMessage(name: String, hint: String, block: suspend () -> T): T = try {
    block()
} catch (e: HttpException) {
    if (e.code == 401 || e.code == 403) throw IOException("$name refused the credentials (HTTP ${e.code}): $hint") else throw e
}

/** Scrapes a results page (sites without a usable API). */
class WebSite(
    private val ctx: Context,
    override val site: Site,
    private val searchUrl: (q: String) -> String,
    private val idRegex: String,
    private val host: String,
    private val price: Double? = null,
    /** The identifier kept for a card (Atomm numbers projects and templates separately). */
    private val idOf: (Card) -> String = { it.id },
) : Provider {
    override suspend fun search(q: String, page: Int, limit: Int, token: String?): List<Model> {
        val cards = WebReader.cards(ctx, searchUrl(q), idRegex, host, page * limit)
        return cards.drop((page - 1) * limit).take(limit).map { c ->
            Model(site, idOf(c), c.title, "", c.img, c.href, null, null, price)
        }
    }

    companion object {
        fun makerWorld(ctx: Context) = WebSite(
            ctx, Site.MAKERWORLD,
            { q -> "https://makerworld.com/en/search/models?keyword=${Uri.encode(q)}" },
            "/models/(\\d+)", "makerworld.com",
        )

        fun thangs(ctx: Context) = WebSite(
            ctx, Site.THANGS,
            { q -> "https://thangs.com/search/${Uri.encode(q)}?scope=thangs" },
            "(?:/designer/[^/]+/3d-model/[^/?#]*-|/m/)(\\d+)(?:[/?#]|$)", "thangs.com",
        )

        /** The "Laser & Cut Models" section of MakerWorld: same page layout and same /models/<id> links. */
        fun makerWorldLaser(ctx: Context) = WebSite(
            ctx, Site.MAKERWORLD_LASER,
            { q -> "https://makerworld.com/en/search/laser-and-cut-models?keyword=${Uri.encode(q)}" },
            "/models/(\\d+)", "makerworld.com",
        )

        /** Atomm (xTool's community of laser projects): projects and customizable templates. Title, picture and link only. */
        fun atomm(ctx: Context) = WebSite(
            ctx, Site.ATOMM,
            { q -> "https://www.atomm.com/search-result?q=${Uri.encode(q)}&type=all" },
            "/(?:project|parametric-template)/(\\d+)-", "atomm.com",
            idOf = { c -> if (c.href.contains("/parametric-template/")) "t${c.id}" else c.id },
        )

        fun thingiverse(ctx: Context) = WebSite(
            ctx, Site.THINGIVERSE,
            { q -> "https://www.thingiverse.com/search?q=${Uri.encode(q)}&type=things&sort=relevant" },
            "/thing:(\\d+)", "thingiverse.com", price = 0.0, // Thingiverse: everything is free
        )
    }
}

/** Official API with an App Token; without a token (or if the API fails) the website is read instead. */
class Thingiverse(ctx: Context) : Provider {
    override val site = Site.THINGIVERSE
    private val web = WebSite.thingiverse(ctx)
    @Volatile private var skipApiUntil = 0L // a refused token is not retried on every search

    override suspend fun search(q: String, page: Int, limit: Int, token: String?): List<Model> {
        // A query made of dots only would be taken for a path segment ("..") by the API address builder.
        if (token == null || q.trim('.', ' ').isEmpty() || System.currentTimeMillis() < skipApiUntil) {
            return web.search(q, page, limit, null)
        }
        return try {
            api(q, page, limit, token)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (apiError: Exception) {
            if (apiError is HttpException && (apiError.code == 401 || apiError.code == 403)) {
                skipApiUntil = System.currentTimeMillis() + 5 * 60 * 1000L
            }
            try { web.search(q, page, limit, null) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (webError: Exception) { throw IOException("${apiError.message}; browser fallback: ${webError.message}") }
        }
    }

    private suspend fun api(q: String, page: Int, limit: Int, token: String): List<Model> {
        val url = HttpUrl.Builder().scheme("https").host("api.thingiverse.com")
            .addPathSegment("search").addPathSegment(q)
            .addQueryParameter("per_page", limit.toString())
            .addQueryParameter("page", page.toString())
            .build()
        val body = Http.get(url, mapOf("Authorization" to "Bearer $token"))
        val root = org.json.JSONTokener(body).nextValue()
        val hits = when (root) {
            is JSONObject -> root.optJSONArray("hits")
            is org.json.JSONArray -> root
            else -> null
        } ?: return emptyList()
        return hits.objects().take(limit).map { h ->
            val id = h.idStr("id")
            Model(
                site, id, h.str("name").orEmpty(),
                h.optJSONObject("creator")?.str("name").orEmpty(),
                h.str("thumbnail"),
                h.str("public_url") ?: if (id.isNotEmpty()) "https://www.thingiverse.com/thing:$id" else "",
                h.lng("like_count"), h.lng("download_count"), 0.0,
            )
        }
    }
}

/** Unofficial GraphQL endpoint used by the Printables website. */
class Printables : Provider {
    override val site = Site.PRINTABLES
    @Volatile private var preferred = 0 // index of the query variant that worked last time

    // `offset` is only declared from page 2; `price` is dropped if the API refuses it.
    private fun query(extra: String, paged: Boolean): String {
        val decl = if (paged) ", §offset: Int" else ""
        val arg = if (paged) ", offset: §offset" else ""
        return ("query Search(§q: String!, §limit: Int$decl) { result: searchPrints2(query: §q, limit: §limit$arg) { " +
            "items { id name slug likesCount downloadCount image { filePath } user { publicUsername } $extra } } }").gql()
    }

    override suspend fun search(q: String, page: Int, limit: Int, token: String?): List<Model> {
        val vars = JSONObject().put("q", q).put("limit", limit)
        if (page > 1) vars.put("offset", (page - 1) * limit)
        val extras = listOf("price", "")
        val data = firstThatWorks(extras.indices.map { (it + preferred) % extras.size }.map { i ->
            suspend { graphql("https://api.printables.com/graphql/", query(extras[i], page > 1), vars).also { preferred = i } }
        })
        val items = data.optJSONObject("result")?.optJSONArray("items") ?: return emptyList()
        return items.objects().map { i ->
            val id = i.idStr("id")
            val slug = i.idStr("slug")
            Model(
                site, id, i.str("name").orEmpty(),
                i.optJSONObject("user")?.str("publicUsername").orEmpty(),
                i.optJSONObject("image")?.str("filePath")?.let { "https://media.printables.com/$it" },
                "https://www.printables.com/model/$id-$slug",
                i.lng("likesCount"), i.lng("downloadCount"), i.dbl("price"),
            )
        }
    }
}

/** Official GraphQL API; credentials are "username:api_key" sent with HTTP Basic auth. */
class Cults(private val laser: Boolean = false) : Provider {
    override val site = if (laser) Site.CULTS_LASER else Site.CULTS
    @Volatile private var preferred = 0 // index of the query variant that worked last time

    private fun query(extra: String, paged: Boolean): String {
        val decl = if (paged) ", §offset: Int" else ""
        val arg = if (paged) ", offset: §offset" else ""
        return ("query Search(§q: String!, §limit: Int$decl) { creationsSearchBatch(query: §q, limit: §limit$arg) { " +
            "results { name(locale: EN) url(locale: EN) shortUrl illustrationImageUrl $extra } } }").gql()
    }

    override suspend fun search(q: String, page: Int, limit: Int, token: String?): List<Model> {
        val (user, key) = splitCredentials(token.orEmpty())
            ?: throw IOException("Cults needs your username and a free API key (Settings → Cults)")
        val auth = "Basic " + Base64.encodeToString("$user:$key".toByteArray(), Base64.NO_WRAP)
        // The API documents no laser filter: add the words designers put in the titles and tags of these files.
        val words = if (laser) "${q.trim()} laser cut" else q
        val vars = JSONObject().put("q", words).put("limit", limit)
        if (page > 1) vars.put("offset", (page - 1) * limit)
        val full = "likesCount downloadsCount price(currency: USD) { cents } creator { nick }"
        val data = withAuthMessage("Cults", "check your username and API key in Settings") {
            // Some field might not exist on the API side: retry with the essential ones first.
            val extras = listOf(full, "")
            firstThatWorks(extras.indices.map { (it + preferred) % extras.size }.map { i ->
                suspend {
                    graphql("https://cults3d.com/graphql", query(extras[i], page > 1), vars, mapOf("Authorization" to auth))
                        .also { preferred = i }
                }
            })
        }
        val rows = data.optJSONObject("creationsSearchBatch")?.optJSONArray("results") ?: return emptyList()
        return rows.objects().map { r ->
            val short = r.str("shortUrl").orEmpty()
            Model(
                site, short.trimEnd('/').substringAfterLast('/').trimStart(':'), r.str("name").orEmpty(),
                r.optJSONObject("creator")?.str("nick").orEmpty(),
                r.str("illustrationImageUrl"),
                r.str("url") ?: short,
                r.lng("likesCount"), r.lng("downloadsCount"),
                r.optJSONObject("price")?.dbl("cents")?.let { it / 100.0 },
            )
        }
    }

    companion object {
        fun splitCredentials(token: String): Pair<String, String>? {
            val i = token.indexOf(':')
            if (i < 0) return null
            val user = token.substring(0, i).trim()
            val key = token.substring(i + 1).trim()
            return if (user.isNotEmpty() && key.isNotEmpty()) user to key else null
        }
    }
}

/** Official API v2 (free key). Fields are read defensively, like the desktop app. */
class MyMiniFactory : Provider {
    override val site = Site.MYMINIFACTORY

    override suspend fun search(q: String, page: Int, limit: Int, token: String?): List<Model> {
        val key = token?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw IOException("MyMiniFactory needs a free API key (Settings → MyMiniFactory)")
        val url = "https://www.myminifactory.com/api/v2/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .addQueryParameter("key", key)
            .addQueryParameter("page", page.toString())
            .addQueryParameter("per_page", minOf(limit, 50).toString())
            .build()
        val body = withAuthMessage("MyMiniFactory", "check the key in Settings") { Http.get(url) }
        val root = org.json.JSONTokener(body).nextValue()
        val items = when (root) {
            is JSONObject -> root.optJSONArray("items") ?: root.optJSONArray("objects")
            is org.json.JSONArray -> root
            else -> null
        } ?: return emptyList()
        return items.objects().map { it ->
            val id = it.idStr("id")
            val thumb = it.optJSONArray("images")?.optJSONObject(0)?.firstText(
                listOf("thumbnail", "url"), listOf("standard", "url"), listOf("original", "url"),
            ) ?: it.firstText(listOf("thumbnail"))
            Model(
                site, id, it.firstText(listOf("name"), listOf("title")).orEmpty(),
                it.firstText(listOf("designer", "name"), listOf("designer", "username"), listOf("designer", "nickname")).orEmpty(),
                thumb,
                it.firstText(listOf("url")) ?: "https://www.myminifactory.com/object/$id",
                it.lng("likes") ?: it.lng("likes_count"), it.lng("downloads") ?: it.lng("downloads_count"),
                it.dbl("price"),
            )
        }
    }
}
