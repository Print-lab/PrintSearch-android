package org.printlab.printsearch.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A model as it was when saved: the library stays readable offline (title, picture, price, counters). */
data class Saved(
    val site: Site, val id: String, val title: String, val author: String, val thumb: String?,
    val url: String, val likes: Int?, val downloads: Int?, val price: Double?, val savedAt: Long,
) {
    val key: String get() = keyOf(site, id)
    fun toModel() = Model(site, id, title, author, thumb, url, likes, downloads, price)

    fun toJson(): JSONObject = JSONObject()
        .put("site", site.slug).put("id", id).put("title", title).put("author", author)
        .put("thumb", thumb).put("url", url).put("likes", likes).put("downloads", downloads)
        .put("price", price).put("savedAt", savedAt)

    companion object {
        fun keyOf(site: Site, id: String) = "${site.slug}:$id"
        fun from(m: Model, now: Long) =
            Saved(m.site, m.id, m.title, m.author.orEmpty(), m.thumb, m.url, m.likes, m.downloads, m.price, now)

        fun fromJson(o: JSONObject): Saved? {
            val site = Site.values().firstOrNull { it.slug == o.optString("site") } ?: return null
            val id = o.str("id") ?: return null
            val url = o.str("url") ?: return null
            if (!url.startsWith("https://") && !url.startsWith("http://")) return null
            return Saved(
                site, id, (o.str("title") ?: "#$id").take(300), (o.str("author") ?: "").take(120),
                o.str("thumb")?.takeIf { it.startsWith("https://") || it.startsWith("http://") }, url,
                o.lng("likes"), o.lng("downloads"), o.dbl("price"), o.optLong("savedAt", 0L),
            )
        }
    }
}

enum class NameResult { OK, EMPTY, EXISTS, LIMIT }

/**
 * Favorites and collections of the user, kept on the phone (same idea and same limits as the desktop
 * app's library.json). Immutable: every change returns a new instance.
 */
data class LibraryData(
    val models: Map<String, Saved> = emptyMap(),        // key -> snapshot
    val favorites: List<String> = emptyList(),          // keys, most recent first
    val collections: Map<String, List<String>> = emptyMap(), // name -> keys, most recent first
) {
    private val favSet: Set<String> by lazy(LazyThreadSafetyMode.NONE) { favorites.toHashSet() }

    fun isFavorite(key: String) = key in favSet
    private fun canAdd(key: String) = key in models || models.size < MAX_MODELS

    private fun withModel(m: Model, now: Long): Map<String, Saved> {
        val key = Saved.keyOf(m.site, m.id)
        return models + (key to Saved.from(m, now)) // refreshes the snapshot with what was just seen
    }

    fun toggleFavorite(m: Model, now: Long): LibraryData {
        val key = Saved.keyOf(m.site, m.id)
        return when {
            isFavorite(key) -> copy(favorites = favorites - key).gc()
            !canAdd(key) -> this
            else -> copy(models = withModel(m, now), favorites = listOf(key) + favorites)
        }
    }

    fun setInCollection(name: String, m: Model, on: Boolean, now: Long): LibraryData {
        val list = collections[name] ?: return this
        val key = Saved.keyOf(m.site, m.id)
        return when {
            on && key in list -> this
            on && !canAdd(key) -> this
            on -> copy(models = withModel(m, now), collections = collections + (name to (listOf(key) + list)))
            else -> copy(collections = collections + (name to (list - key))).gc()
        }
    }

    fun createCollection(raw: String): Pair<LibraryData, NameResult> {
        val name = raw.trim().take(MAX_NAME)
        return when {
            name.isEmpty() -> this to NameResult.EMPTY
            collections.keys.any { it.equals(name, true) } -> this to NameResult.EXISTS
            collections.size >= MAX_COLLECTIONS -> this to NameResult.LIMIT
            else -> copy(collections = collections + (name to emptyList())) to NameResult.OK
        }
    }

    fun renameCollection(old: String, raw: String): Pair<LibraryData, NameResult> {
        val name = raw.trim().take(MAX_NAME)
        return when {
            name.isEmpty() -> this to NameResult.EMPTY
            old !in collections -> this to NameResult.EMPTY
            collections.keys.any { it != old && it.equals(name, true) } -> this to NameResult.EXISTS
            else -> copy(collections = collections.entries.associate { (if (it.key == old) name else it.key) to it.value }) to NameResult.OK
        }
    }

    fun deleteCollection(name: String) = copy(collections = collections - name).gc()
    fun removeFromFavorites(key: String) = copy(favorites = favorites - key).gc()
    fun removeFromCollection(name: String, key: String): LibraryData {
        val list = collections[name] ?: return this
        return copy(collections = collections + (name to (list - key))).gc()
    }

    /** Forgets the snapshots that no list refers to any more. */
    private fun gc(): LibraryData {
        val used = HashSet<String>(favorites)
        collections.values.forEach { used.addAll(it) }
        return if (used.size == models.size) this else copy(models = models.filterKeys { it in used })
    }

    fun toJson(): JSONObject = JSONObject()
        .put("version", 1)
        .put("models", JSONArray(models.values.map { it.toJson() }))
        .put("favorites", JSONArray(favorites))
        .put("collections", JSONArray(collections.map { (n, k) -> JSONObject().put("name", n).put("models", JSONArray(k)) }))

    companion object {
        const val MAX_MODELS = 10_000
        const val MAX_COLLECTIONS = 200
        const val MAX_NAME = 60

        /** Lenient: bad entries are dropped, dangling keys removed, duplicates merged (a hand-edited file is repaired). */
        fun fromJson(text: String): LibraryData {
            val root = JSONObject(text)
            val models = LinkedHashMap<String, Saved>()
            root.optJSONArray("models")?.objects()?.forEach { o ->
                if (models.size < MAX_MODELS) Saved.fromJson(o)?.let { models.putIfAbsent(it.key, it) }
            }
            fun keys(a: JSONArray?): List<String> =
                (0 until (a?.length() ?: 0)).mapNotNull { a?.optString(it) }.filter { it in models }.distinct()
            val favorites = keys(root.optJSONArray("favorites"))
            val collections = LinkedHashMap<String, List<String>>()
            root.optJSONArray("collections")?.objects()?.forEach { o ->
                val name = o.optString("name").trim().take(MAX_NAME)
                if (name.isNotEmpty() && collections.size < MAX_COLLECTIONS && collections.keys.none { it.equals(name, true) }) {
                    collections[name] = keys(o.optJSONArray("models"))
                }
            }
            return LibraryData(models, favorites, collections).gc()
        }
    }
}

/** library.json in the app's private storage. Written atomically; a corrupted file is set aside as library.json.bad. */
class LibraryStore(private val dir: File) {
    private val file get() = File(dir, "library.json")

    fun load(): LibraryData {
        if (!file.exists()) return LibraryData()
        return try {
            LibraryData.fromJson(file.readText())
        } catch (e: Exception) {
            runCatching {
                val bad = File(dir, "library.json.bad")
                bad.delete()
                file.renameTo(bad)
            }
            LibraryData()
        }
    }

    fun save(data: LibraryData) {
        val tmp = File(dir, "library.json.tmp")
        tmp.writeText(data.toJson().toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}
