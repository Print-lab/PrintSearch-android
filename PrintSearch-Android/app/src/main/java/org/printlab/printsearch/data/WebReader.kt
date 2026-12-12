package org.printlab.printsearch.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import kotlin.coroutines.resume

data class Card(val id: String, val title: String, val href: String, val img: String?)

/**
 * Android counterpart of the desktop "background browser" (browser.rs): loads a results page in an
 * off-screen WebView, scrolls it until enough cards are found (or nothing new appears), and extracts
 * every link matching `idRegex`.
 *
 * Speed: creating a WebView is expensive, so up to [MAX_PARALLEL] of them are kept in a small pool and
 * reused (destroyed after [IDLE_MS] of inactivity); two sites can be read at the same time.
 * Hardened: https only, navigation limited to the site, no file access, no JS bridge.
 */
object WebReader {
    private const val MAX_PARALLEL = 2
    private const val IDLE_MS = 60_000L
    private const val TTL_MS = 10 * 60 * 1000L

    private val permits = Semaphore(MAX_PARALLEL)
    private val main = Handler(Looper.getMainLooper())

    private class Cached(val at: Long, val cards: List<Card>, val exhausted: Boolean)
    private val cache = HashMap<String, Cached>() // guarded by itself

    // Same extraction script as the desktop app (src/browser.rs); __RE__ = the model-link regex.
    private const val JS = """(function(){
  var re = new RegExp(__RE__);
  var map = new Map();
  var line = function(t){ return (t || '').trim().split('\n').map(function(s){return s.trim();}).find(function(s){return s;}) || ''; };
  document.querySelectorAll('a[href]').forEach(function(a){
    var m = a.getAttribute('href').match(re);
    if (!m) return;
    var img = a.querySelector('img');
    var title = a.getAttribute('title') || a.getAttribute('aria-label') || (img && img.alt) || line(a.innerText);
    if (!title) {
      var p = a.parentElement;
      for (var i = 0; i < 3 && p && !title; i++, p = p.parentElement) {
        if ((p.innerText || '').length < 300) title = line(p.innerText);
      }
    }
    var cur = map.get(m[1]) || { id: m[1], title: '', href: a.href, img: null };
    if (!cur.title && title) cur.title = title;
    if (!cur.img && img) {
      var s = img.currentSrc || img.getAttribute('data-src') || img.src || '';
      if (s && s.indexOf('data:') !== 0) cur.img = s;
    }
    map.set(m[1], cur);
  });
  var cards = Array.from(map.values()).map(function(c){ c.title = c.title || ('#' + c.id); return c; });
  return JSON.stringify({ cards: cards, title: document.title,
    text: (document.body ? document.body.innerText : '').replace(/\s+/g, ' ').slice(0, 120) });
})()"""

    // ---- WebView pool (main thread only) ----

    private class Guard : WebViewClient() {
        @Volatile var host = ""
        var dead = false

        // true = block. Only https pages of the expected site may be navigated to.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val u = request.url
            val h = u.host ?: return true
            return !(u.scheme == "https" && (h == host || h.endsWith(".$host")))
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            dead = true // the pool will discard it; returning true keeps the app alive
            return true
        }
    }

    private class Slot(val wv: WebView, val guard: Guard)

    private val idle = ArrayDeque<Slot>()
    private val reaper = Runnable { while (idle.isNotEmpty()) idle.removeLast().wv.destroy() }

    @SuppressLint("SetJavaScriptEnabled")
    private fun acquire(ctx: Context): Slot {
        main.removeCallbacks(reaper)
        idle.removeLastOrNull()?.let { return it }
        val guard = Guard()
        val wv = WebView(ctx.applicationContext)
        wv.settings.apply {
            javaScriptEnabled = true // required to render the result list
            domStorageEnabled = true
            blockNetworkImage = true // like the desktop reader: only the image addresses are needed
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            setGeolocationEnabled(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
            // Desktop layout: the extraction script was written against the desktop pages.
            userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        }
        wv.webViewClient = guard
        // An off-screen WebView has no size: give it one, or lazy lists and scrolling do nothing.
        wv.layout(0, 0, 1080, 1920)
        return Slot(wv, guard)
    }

    private fun release(slot: Slot) {
        slot.wv.stopLoading()
        if (slot.guard.dead) {
            slot.wv.destroy()
        } else {
            slot.wv.loadUrl("about:blank") // drop the page (memory, timers) but keep the engine warm
            idle.addLast(slot)
        }
        main.removeCallbacks(reaper)
        main.postDelayed(reaper, IDLE_MS)
    }

    // ---- Public API ----

    suspend fun cards(ctx: Context, url: String, idRegex: String, host: String, needed: Int): List<Card> {
        val now = SystemClock.elapsedRealtime()
        synchronized(cache) { cache[url] }
            ?.takeIf { now - it.at < TTL_MS && (it.cards.size >= needed || it.exhausted) }
            ?.let { return it.cards }

        val (cards, exhausted) = permits.withPermit {
            withContext(Dispatchers.Main) {
                val slot = acquire(ctx)
                try {
                    scrape(slot, url, idRegex, host, needed)
                } finally {
                    release(slot)
                }
            }
        }
        synchronized(cache) {
            if (cache.size > 20) cache.clear()
            cache[url] = Cached(SystemClock.elapsedRealtime(), cards, exhausted)
        }
        return cards
    }

    private suspend fun scrape(slot: Slot, url: String, idRegex: String, host: String, needed: Int): Pair<List<Card>, Boolean> {
        val wv = slot.wv
        slot.guard.host = host
        wv.loadUrl(url)

        val js = JS.replace("__RE__", JSONObject.quote(idRegex))
        val start = SystemClock.uptimeMillis()
        var cards = emptyList<Card>()
        var stagnant = 0
        var exhausted = false
        var diag = ""
        while (SystemClock.uptimeMillis() - start < 35_000) {
            delay(250)
            val scan = eval(wv, js)
            val found = scan?.optJSONArray("cards")
            if (scan == null || found == null || found.length() == 0) {
                diag = "title \"${scan?.optString("title").orEmpty()}\", start of the text: \"${scan?.optString("text").orEmpty()}\""
                continue
            }
            val list = (0 until found.length()).mapNotNull { found.optJSONObject(it) }.map {
                Card(it.optString("id"), it.optString("title"), it.optString("href"), it.optString("img").takeIf { s -> s.isNotBlank() && s != "null" })
            }
            stagnant = if (list.size > cards.size) 0 else stagnant + 1
            cards = list
            if (cards.size >= needed) break
            if (stagnant >= 12) { exhausted = true; break } // ~3 s without a new card: end of the results
            wv.evaluateJavascript("window.scrollTo(0, document.body.scrollHeight)", null)
        }
        if (cards.isEmpty()) {
            throw IOException("No result read after ${(SystemClock.uptimeMillis() - start) / 1000} s - $diag")
        }
        return cards to exhausted
    }

    private suspend fun eval(wv: WebView, js: String): JSONObject? = suspendCancellableCoroutine { c ->
        wv.evaluateJavascript(js) { raw ->
            val parsed = try {
                (JSONTokener(raw).nextValue() as? String)?.let { JSONObject(it) }
            } catch (e: Exception) { null }
            if (c.isActive) c.resume(parsed)
        }
    }
}
