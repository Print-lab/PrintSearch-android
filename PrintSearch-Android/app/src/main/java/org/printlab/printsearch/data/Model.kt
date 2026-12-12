package org.printlab.printsearch.data

enum class SearchMode { STANDALONE, SERVER }

enum class Site(val label: String, val needsKey: Boolean, val slug: String) {
    THINGIVERSE("Thingiverse", false, "thingiverse"),
    PRINTABLES("Printables", false, "printables"),
    MAKERWORLD("MakerWorld", false, "makerworld"),
    THANGS("Thangs", false, "thangs"),
    CULTS("Cults", true, "cults3d"),
    MYMINIFACTORY("MyMiniFactory", true, "myminifactory"),
}

data class Model(
    val site: Site,
    val id: String,
    val title: String,
    val author: String?,
    val thumb: String?,
    val url: String,
    val likes: Int?,
    val downloads: Int?,
    /** null = unknown, 0 = free, > 0 = paid (same meaning as the desktop app). */
    val price: Double?,
)

enum class Sort { RELEVANCE, LIKES, DOWNLOADS }
enum class PriceFilter { ALL, FREE, PAID }

data class Filters(
    val sites: Set<Site> = Site.values().toSet(),
    val price: PriceFilter = PriceFilter.ALL,
    val sort: Sort = Sort.RELEVANCE,
    val minLikes: Int = 0,
    val minDownloads: Int = 0,
    val perSite: Int = 12,
)

/** How many filters differ from the defaults (badge on the Filters button). */
fun Filters.activeCount(): Int = listOf(
    sites.size != Site.values().size, price != PriceFilter.ALL, sort != Sort.RELEVANCE,
    minLikes > 0, minDownloads > 0, perSite != 12,
).count { it }

sealed class SiteResult {
    abstract val site: Site
    data class Ok(override val site: Site, val items: List<Model>) : SiteResult()
    data class Err(override val site: Site, val message: String) : SiteResult()
    data class Skipped(override val site: Site) : SiteResult()
}

/**
 * Defensive clean-up of data coming from sites or from a (possibly hostile) server:
 * only http(s) links are kept (blocks javascript:, intent:, file:, tel:...), and thumbnails are
 * upgraded to https unless [allowCleartext] (server mode on a local network).
 */
fun Model.sanitized(allowCleartext: Boolean): Model? {
    var u = url.trim()
    if (u.startsWith("http://") && !allowCleartext) u = "https://" + u.removePrefix("http://")
    if (!u.startsWith("https://") && !u.startsWith("http://")) return null
    val id = id.trim().ifEmpty { u } // no identifier: the address identifies the model (Cults short link missing)
    val t = thumb?.trim()?.let {
        when {
            it.startsWith("https://") -> it
            it.startsWith("http://") -> if (allowCleartext) it else "https://" + it.removePrefix("http://")
            else -> null
        }
    }
    val name = title.trim().ifEmpty { "#" + id.trimEnd('/').substringAfterLast('/') }
    return copy(id = id, url = u, thumb = t, title = name.take(300), author = author?.trim()?.take(120))
}
