package org.printlab.printsearch.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM with a key that never leaves the Android Keystore (replaces the deprecated security-crypto library). */
internal class KeystoreBox(private val alias: String = "printsearch_secrets") {
    // Loading/creating the key is slow (Keystore): done once, then kept.
    private val secretKey: SecretKey by lazy {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey) ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        }
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secretKey)
        return Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    /** null when the value is corrupted or the key was lost (e.g. after a backup restore). */
    fun decrypt(text: String): String? = try {
        val raw = Base64.decode(text, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, raw, 0, 12))
        String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    } catch (e: Exception) { null }
}

/**
 * Secrets (tokens/keys) are stored encrypted with a Keystore key. If the Keystore is unavailable they
 * are kept in memory for the session (never written in clear) and [secureStorage] is false so the UI
 * can warn. Settings and history are non-secret.
 */
class Prefs(ctx: Context) {
    private val plain: SharedPreferences = ctx.getSharedPreferences("printsearch_settings", Context.MODE_PRIVATE)

    // Created on first use, never at startup: the Keystore is slow and must not block the first screen.
    private val box: KeystoreBox? by lazy {
        try {
            KeystoreBox().also { check(it.decrypt(it.encrypt("ping")) == "ping") }
        } catch (e: Exception) {
            null
        }
    }

    private val memTokens = mutableMapOf<Site, String>()
    private val cache = HashMap<Site, String>() // decrypted tokens, guarded by itself

    /** May initialise the Keystore: call it from a background thread. */
    val secureStorage: Boolean get() = box != null

    // The laser sections of Cults and MakerWorld use the key saved for the 3D site: everything is keyed by `credentials`.
    private fun key(site: Site) = "enc_token_${site.credentials.name}"
    private fun flag(site: Site) = "has_token_${site.credentials.name}"

    /** Cheap (no decryption): is something saved for this site? */
    fun hasToken(site: Site): Boolean {
        val s = site.credentials
        return plain.getBoolean(flag(s), false) || plain.contains(key(s)) || synchronized(cache) { memTokens.containsKey(s) }
    }

    /** Decrypts on first use, then served from memory. Call from a background thread. */
    fun token(site: Site): String? = synchronized(cache) {
        val s = site.credentials
        cache[s] ?: load(s)?.also { cache[s] = it }
    }

    private fun load(site: Site): String? {
        memTokens[site]?.let { return it }
        val enc = plain.getString(key(site), null) ?: return null
        return box?.decrypt(enc)?.takeIf { it.isNotBlank() }
    }

    fun setToken(site: Site, value: String) = synchronized(cache) {
        val s = site.credentials
        val v = value.trim()
        if (v.isEmpty()) {
            cache.remove(s); memTokens.remove(s)
            plain.edit().remove(key(s)).remove(flag(s)).apply()
        } else {
            val b = box
            if (b != null) {
                plain.edit().putString(key(s), b.encrypt(v)).putBoolean(flag(s), true).apply()
            } else {
                memTokens[s] = v
            }
            cache[s] = v
        }
        Unit
    }

    var mode: SearchMode
        get() = try { SearchMode.valueOf(plain.getString("mode", "STANDALONE")!!) } catch (e: Exception) { SearchMode.STANDALONE }
        set(v) { plain.edit().putString("mode", v.name).apply() }

    var serverUrl: String?
        get() = plain.getString("server_url", null)?.takeIf { it.isNotBlank() }
        set(v) { plain.edit().apply { if (v.isNullOrBlank()) remove("server_url") else putString("server_url", v) }.apply() }

    // ---- API key of a PrintSearch 0.6.0 server: a secret, stored like the keys of the sites ----
    private var serverKeyCache: String? = null // guarded by `cache`
    private var serverKeyMem: String? = null   // only when the Keystore is unavailable

    fun hasServerKey(): Boolean =
        plain.getBoolean("has_server_key", false) || plain.contains("enc_server_key") || synchronized(cache) { serverKeyMem != null }

    /** Decrypts on first use, then served from memory. Call from a background thread. */
    fun serverKey(): String? = synchronized(cache) {
        serverKeyCache ?: (serverKeyMem ?: plain.getString("enc_server_key", null)?.let { box?.decrypt(it) })
            ?.takeIf { it.isNotBlank() }?.also { serverKeyCache = it }
    }

    fun setServerKey(value: String) = synchronized(cache) {
        val v = value.trim()
        if (v.isEmpty()) {
            serverKeyCache = null; serverKeyMem = null
            plain.edit().remove("enc_server_key").remove("has_server_key").apply()
        } else {
            val b = box
            if (b != null) plain.edit().putString("enc_server_key", b.encrypt(v)).putBoolean("has_server_key", true).apply()
            else serverKeyMem = v
            serverKeyCache = v
        }
        Unit
    }

    /** "system", "light" or "dark" (PrintSearch 0.6.0). */
    var theme: String
        get() = plain.getString("theme", "system")?.takeIf { it == "light" || it == "dark" } ?: "system"
        set(v) { plain.edit().putString("theme", v).apply() }

    /** Main colour, "#rrggbb"; "" = the default blue (PrintSearch 0.6.0). */
    var accent: String
        get() = plain.getString("accent", "")?.takeIf { Accent.isHex(it) } ?: ""
        set(v) { plain.edit().putString("accent", if (Accent.isHex(v)) v.lowercase() else "").apply() }

    /** Sites the person unticked: they stay unticked after a restart (fixed in PrintSearch 0.6.0). */
    var disabledSites: Set<Site>
        get() = plain.getString("disabled_sites", "").orEmpty().split(',').mapNotNull { Site.fromSlug(it) }.toSet()
        set(v) { plain.edit().putString("disabled_sites", v.joinToString(",") { it.slug }).apply() }

    /** Laser mode (PrintSearch 0.5.0): search laser cutting and engraving files instead of 3D models. */
    var laserMode: Boolean
        get() = plain.getBoolean("laser_mode", false)
        set(v) { plain.edit().putBoolean("laser_mode", v).apply() }

    /** Existing users (settings already saved) are not shown the guide after an update. */
    var guideDone: Boolean
        get() = plain.getBoolean("guide_done", plain.all.isNotEmpty())
        set(v) { plain.edit().putBoolean("guide_done", v).apply() }

    var historyEnabled: Boolean
        get() = plain.getBoolean("history_enabled", true)
        set(v) { plain.edit().putBoolean("history_enabled", v).apply() }

    fun history(): List<String> = try {
        val a = JSONArray(plain.getString("history", "[]"))
        (0 until a.length()).map { a.getString(it) }
    } catch (e: Exception) { emptyList() }

    fun addHistory(q: String) {
        if (!historyEnabled) return
        val list = (listOf(q) + history().filter { !it.equals(q, true) }).take(10)
        plain.edit().putString("history", JSONArray(list).toString()).apply()
    }

    fun removeHistory(q: String) {
        plain.edit().putString("history", JSONArray(history().filter { !it.equals(q, true) }).toString()).apply()
    }

    fun clearHistory() { plain.edit().remove("history").apply() }

    /** Masks any saved secret in a message (errors must never leak a key). */
    fun scrub(msg: String): String {
        var m = msg
        Site.PRINT.forEach { s ->
            token(s)?.split(":")?.filter { it.length >= 6 }?.forEach { m = m.replace(it, "***") }
        }
        serverKey()?.takeIf { it.length >= 6 }?.let { m = m.replace(it, "***") }
        return m
    }
}
