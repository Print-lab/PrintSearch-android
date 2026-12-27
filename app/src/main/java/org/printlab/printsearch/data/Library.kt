package org.printlab.printsearch.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val MAX_URL = 2000

private fun clean(s: String, max: Int) = s.trim().filter { !it.isISOControl() }.take(max)

private fun isWebUrl(s: String): Boolean {
    val l = s.lowercase()
    return (l.startsWith("https://") || l.startsWith("http://")) && s.length <= MAX_URL && s.none { it.isISOControl() || it.isWhitespace() }
}

/** A model as it was when saved: the library stays readable offline (title, picture, price, counters). */
data class Saved(
    val site: Site, val id: String, val title: String, val author: String, val thumb: String?,
    val url: String, val likes: Int?, val downloads: Int?, val price: Double?, val savedAt: Long,
) {
    val key: String get() = keyOf(site, id)
    fun toModel() = Model(site, id, title, author, thumb, url, likes, downloads, price)

    /** The model as the desktop app writes it in library.json. */
    fun toDesktopJson(): JSONObject = JSONObject()
        .put("site", site.slug).put("id", id).put("title", title).put("author", author)
        .put("url", url).put("thumbnail", thumb ?: JSONObject.NULL).put("price", price ?: JSONObject.NULL)
        .put("likes", likes ?: JSONObject.NULL).put("downloads", downloads ?: JSONObject.NULL)

    companion object {
        fun keyOf(site: Site, id: String) = "${site.slug}:$id"
        fun from(m: Model, now: Long) =
            Saved(m.site, m.id, m.title, m.author.orEmpty(), m.thumb, m.url, m.likes, m.downloads, m.price, now)

        /**
         * Reads a model of a library file (the desktop app's or this app's older one) with the desktop app's rules:
         * the file is untrusted, so only web addresses and bounded text are kept. null = unusable.
         */
        fun fromJson(o: JSONObject, now: Long): Saved? {
            val site = Site.fromSlug(o.optString("site")) ?: return null
            val id = o.str("id") ?: return null
            if (id.length > 200 || id.any { it.isISOControl() }) return null
            val url = (o.str("url") ?: return null).trim().replace(" ", "%20")
            if (!isWebUrl(url)) return null
            val thumb = (o.str("thumbnail") ?: o.str("thumb"))?.trim()?.replace(" ", "%20")?.takeIf { isWebUrl(it) }
            val price = o.dbl("price")?.takeIf { it.isFinite() && it >= 0.0 }
            return Saved(
                site, id, clean(o.str("title").orEmpty(), 300).ifEmpty { "(untitled)" }, clean(o.str("author").orEmpty(), 200),
                thumb, url, o.lng("likes"), o.lng("downloads"), price, now,
            )
        }
    }
}

/** What importing a library file changed (or, for a preview, would change). */
data class MergeReport(
    val models: Int = 0, val favorites: Int = 0, val collectionsCreated: Int = 0, val collectionItems: Int = 0, val skipped: Int = 0,
) {
    val isEmpty: Boolean get() = models == 0 && favorites == 0 && collectionsCreated == 0 && collectionItems == 0
}

enum class NameResult { OK, EMPTY, EXISTS, LIMIT }

/**
 * Favorites and collections of the user, kept on the phone: the same idea, the same limits and the same file format
 * (library.json) as the desktop app. Immutable: every change returns a new instance.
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

    /**
     * ADDS the favorites and collections of [file] (the `library` of a settings file, or a whole library.json) to this
     * library, with the desktop app's rules (`Library::merge_json`): nothing is deleted or reordered, a collection of the
     * same name is completed, an unusable entry is skipped and counted. Returns this very instance when nothing changes.
     */
    fun merge(file: JSONObject, now: Long): Pair<LibraryData, MergeReport> {
        var skipped = 0
        val models = LinkedHashMap(this.models)
        val keyOf = HashMap<String, String>() // key written in the file -> key used here
        file.optJSONObject("models")?.let { mo ->
            for (k in mo.keys()) {
                val s = mo.optJSONObject(k)?.let { Saved.fromJson(it, now) }
                if (s == null || (s.key !in models && models.size >= MAX_MODELS)) {
                    skipped++
                } else {
                    models[s.key] = s
                    keyOf[k] = s.key
                }
            }
        }
        val favorites = ArrayList(this.favorites)
        val favSet = HashSet(favorites)
        var addedFavorites = 0
        file.optJSONArray("favorites")?.let { a ->
            for (i in 0 until a.length()) {
                val key = (a.opt(i) as? String)?.let { keyOf[it] }
                if (key == null) skipped++
                else if (favSet.add(key)) { favorites.add(key); addedFavorites++ }
            }
        }
        val cols = LinkedHashMap(this.collections)
        var created = 0
        var addedItems = 0
        file.optJSONArray("collections")?.objects()?.forEach { c ->
            val name = cleanName(c.opt("name") as? String)
            if (name == null) { skipped++; return@forEach }
            var target = cols.keys.firstOrNull { it.equals(name, ignoreCase = true) }
            if (target == null) {
                if (cols.size >= MAX_COLLECTIONS) { skipped++; return@forEach } // too many collections
                cols[name] = emptyList()
                target = name
                created++
            }
            val items = ArrayList(cols.getValue(target))
            c.optJSONArray("items")?.let { a ->
                for (i in 0 until a.length()) {
                    val key = (a.opt(i) as? String)?.let { keyOf[it] }
                    if (key == null) skipped++
                    else if (key !in items) { items.add(key); addedItems++ }
                }
            }
            cols[target] = items
        }
        val merged = LibraryData(models, favorites, cols).gc() // a model that nothing of the file refers to is not kept
        val report = MergeReport(merged.models.keys.count { it !in this.models }, addedFavorites, created, addedItems, skipped)
        return (if (merged == this) this else merged) to report
    }

    /** The desktop app's library.json format: models by key, favorites, collections (id, name, created, items). */
    fun toJson(now: Long = System.currentTimeMillis() / 1000): JSONObject {
        val m = JSONObject()
        models.keys.sorted().forEach { m.put(it, models.getValue(it).toDesktopJson()) }
        val cols = JSONArray()
        collections.entries.forEachIndexed { i, (name, keys) ->
            cols.put(JSONObject().put("id", "c${i + 1}").put("name", name).put("created", now).put("items", JSONArray(keys)))
        }
        return JSONObject().put("models", m).put("favorites", JSONArray(favorites)).put("collections", cols).put("next_id", collections.size)
    }

    companion object {
        const val MAX_MODELS = 10_000
        const val MAX_COLLECTIONS = 200
        const val MAX_NAME = 60

        /** Same checks as the desktop app's `clean_name` (too long is refused, not cut). */
        fun cleanName(raw: String?): String? {
            val n = raw?.trim() ?: return null
            return n.takeIf { it.isNotEmpty() && it.length <= MAX_NAME && n.none { c -> c.isISOControl() } }
        }

        /**
         * Reads library.json: the desktop app's format, or the one of the first versions of this app (models as a list,
         * collections with "models"), so nothing saved earlier is lost. Bad entries are dropped.
         */
        fun fromJson(text: String): LibraryData {
            val root = JSONObject(text.removePrefix("\uFEFF"))
            return LibraryData().merge(if (root.opt("models") is JSONArray) fromLegacy(root) else root, 0L).first
        }

        private fun fromLegacy(root: JSONObject): JSONObject {
            val models = JSONObject()
            root.optJSONArray("models")?.objects()?.forEach { o -> models.put("${o.optString("site")}:${o.optString("id")}", o) }
            val cols = JSONArray()
            root.optJSONArray("collections")?.objects()?.forEach { c ->
                cols.put(JSONObject().put("name", c.opt("name")).put("items", c.optJSONArray("models") ?: JSONArray()))
            }
            return JSONObject().put("models", models).put("favorites", root.optJSONArray("favorites") ?: JSONArray()).put("collections", cols)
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
