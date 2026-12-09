# PrintSearch for Android

**English** · [Français](README.fr.md) · [Deutsch](README.de.md)

Native Android companion of [PrintSearch](https://github.com/Print-lab/PrintSearch): one search box for 3D-printing models on **Thingiverse, Printables, MakerWorld, Thangs, Cults and MyMiniFactory**. Kotlin + Jetpack Compose, GPL-3.0. The app language can be set in Settings on every Android version (English, French, German). The interface, colours (light/dark), texts (English, French, German) and site icons come from the desktop app's `web/index.html`; the providers are ports of its `src/providers/*.rs`.

> Coded with the help of an AI. **Not yet compiled or run on a device.** Not affiliated with any of the sites; respect each model's license.

## Build

Toolchain: Android Studio with **AGP 9.4.0**, **Gradle 9.6.0**, JDK 17 or newer (the JDK bundled with Android Studio is fine), Compose BOM 2026.08.00, `compileSdk` 37 (Studio offers to install the SDK Platform 37), built-in Kotlin (no `kotlin-android` plugin).

1. Open this folder in Android Studio. If there is no Gradle wrapper jar, let Studio sync, or run `gradle wrapper --gradle-version 9.6.0`.
2. Run on a device/emulator (Android 8.0+), or `./gradlew assembleDebug`.
3. Copy the `LICENSE` file (GPL-3.0) from the main repository into this folder.

Performance: a **debug** build is several times slower than a release one (no optimisation, Compose debug overhead). To judge startup speed use *Build → Select Build Variant → release* (it is signed with the debug key so it runs straight from Studio).

### "Invalid Gradle JDK configuration found / Undefined java.home on gradle/config.properties"

Android Studio keeps the Gradle JDK of a project in `gradle/config.properties` (`java.home=...`, machine-specific, ignored by git). The warning means that file has no `java.home`. Either:

- *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK*: pick a JDK 17+ (for example the embedded `jbr`), then sync; Studio rewrites the file; or
- edit `gradle/config.properties` and add the line `java.home=/path/to/jdk` (on Linux the JDK bundled with Studio is usually `<Android Studio folder>/jbr`).

## Two search modes (Settings)

- **Search on this phone**: the app queries the sites itself.
- **Connect to a PrintSearch server**: the app calls `GET /api/search` of your server (desktop app or headless). No keys are needed on the phone. On the server start PrintSearch with `PRINTSEARCH_BIND=0.0.0.0` and add the address used by the phone to `PRINTSEARCH_ALLOWED_HOSTS`; the port is fixed (8787) and can be omitted in the app. Other computers can only search, so tokens and likes stay on the server. Plain `http://` is accepted only on a local network.

The app sends only `q`, `sites`, `limit` and `page`: the server rejects any other value of `price` (`all|free|paid`) or `sort` with HTTP 400, and filtering/sorting is done on the phone anyway so a filter change needs no new request.

## Sites (standalone mode)

| Site | Method | Needs |
|---|---|---|
| Thingiverse | official API, else the site read in a WebView | App Token (optional) |
| Printables | unofficial GraphQL (`searchPrints2`) | nothing |
| MakerWorld, Thangs | results page read in an off-screen WebView | nothing (an anti-bot check can block it) |
| Cults | official GraphQL, Basic auth | username + API key |
| MyMiniFactory | official API v2 | API key |

Sites that need a key are skipped, with a notice, until one is saved. Keys are encrypted with an Android Keystore key and are masked in error messages.

## Security & robustness

- Keys: encrypted with an Android Keystore key (AES-256-GCM; the deprecated security-crypto library is no longer used, so keys saved by version 0.1 must be entered again); if the Keystore is unavailable they stay in memory and Settings shows a warning. Backups are disabled.
- Network: responses capped at 5 MB, https→http redirects refused, calls cancelled with the search; `http://` servers only on private/loopback/CGNAT ranges, `.local` or single-label names.
- Data from sites/servers is sanitised: only http(s) links open; thumbnails are upgraded to https (except a local server).
- WebView reader: https only, navigation limited to the site, no file access, no JS bridge, Safe Browsing on.
- Results are cached 10 minutes (60 entries); *Settings → Advanced* clears it.

## Not verified

- Nothing has been compiled or run on a device.
- The WebView reader (MakerWorld, Thangs, Thingiverse fallback) reuses the desktop extraction script, but an Android WebView is not headless Chrome: layout, lazy loading and anti-bot checks may behave differently.
- Not implemented: like / add to collection, OAuth login, update check, console and logs.
