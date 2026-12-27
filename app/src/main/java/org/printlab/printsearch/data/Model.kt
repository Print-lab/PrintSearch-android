package org.printlab.printsearch.data

enum class SearchMode { STANDALONE, SERVER }

/** What is searched: 3D models to print, or files for laser cutting and engraving (PrintSearch 0.5.0). */
enum class Kind { PRINT, LASER }

enum class Site(val label: String, val needsKey: Boolean, val slug: String, val kind: Kind = Kind.PRINT) {
    THINGIVERSE("Thingiverse", false, "thingiverse"),
    PRINTABLES("Printables", false, "printables"),
    MAKERWORLD("MakerWorld", false, "makerworld"),
    THANGS("Thangs", false, "thangs"),
    CULTS("Cults", true, "cults3d"),
    MYMINIFACTORY("MyMiniFactory", true, "myminifactory"),

    // Laser mode. The slugs are the keys the desktop app and its server use.
    MAKERWORLD_LASER("MakerWorld Laser", false, "makerworld-laser", Kind.LASER),
    ATOMM("Atomm", false, "atomm", Kind.LASER),
    CULTS_LASER("Cults Laser", true, "cults-laser", Kind.LASER);

    /** The site whose saved key this one uses: the laser sections of Cults and MakerWorld are the same accounts. */
    val credentials: Site
        get() = when (this) {
            CULTS_LASER -> CULTS
            MAKERWORLD_LASER -> MAKERWORLD
            else -> this
        }

    companion object {
        val PRINT: List<Site> = values().filter { it.kind == Kind.PRINT }
        val LASER: List<Site> = values().filter { it.kind == Kind.LASER }
        fun of(kind: Kind): List<Site> = if (kind == Kind.LASER) LASER else PRINT
        fun fromSlug(slug: String): Site? = values().firstOrNull { it.slug == slug }
    }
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

/** How many filters differ from the defaults for [kind] (badge on the Filters button). */
fun Filters.activeCount(kind: Kind): Int = listOf(
    Site.of(kind).any { it !in sites }, price != PriceFilter.ALL, sort != Sort.RELEVANCE,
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
