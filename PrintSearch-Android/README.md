# PrintSearch for Android

**English** · [Français](README.fr.md) · [Deutsch](README.de.md)

Native Android companion of [PrintSearch](https://github.com/Print-lab/PrintSearch): one search box for 3D-printing models on **Thingiverse, Printables, MakerWorld, Thangs, Cults and MyMiniFactory**. Kotlin + Jetpack Compose, GPL-3.0.

The interface, colours (light and dark), texts (English, French, German) and site icons come from the desktop app's `web/index.html`; the providers are ports of its `src/providers`. It was developed with the help of an AI and tested by its author on a real device (debug and signed release builds).

## Features

- Search all six sites at once; results appear site by site, interleaved, as soon as each one answers.
- Filters: sites, price (all / free / paid), sort (relevance / likes / downloads), minimum likes and downloads, results per site (6 to 100). They live in a bottom sheet with large touch targets; the active count is shown on the button. Changing a filter never needs a new request.
- **Favorites (★) and collections**, like in PrintSearch 0.3.5: every card has a ★ button and a 📁 button to put the model in one or several collections of your own (create them on the spot). The **★ My library** page (next to the settings button) lists favorites and each collection, with a filter box, rename / delete, *Remove from this collection* and an **Export (JSON)** button. Everything is stored on the phone (`library.json`, up to 10,000 models and 200 collections), keeps the title, author, picture, price and counters seen when saved, and is readable offline. It works in both search modes.
- Search history (optional, can be cleared), result cache for 10 minutes, "Load more" pagination.
- Light and dark theme following the system, same palette as the desktop app.
- Language chosen in Settings on every Android version: English, French or German (or the system language).
- Two search modes, see below.

## Search modes (Settings)

- **Search on this phone**: the app queries the sites itself.
- **Connect to a PrintSearch server**: the app calls `GET /api/search` of your PrintSearch server (desktop app or headless). No keys are needed on the phone, and the server's own keys and browser are used. On the server, start PrintSearch with `PRINTSEARCH_BIND=0.0.0.0` and add the address the phone uses to `PRINTSEARCH_ALLOWED_HOSTS`. The server's port (8787) is fixed and can be omitted in the app. Other computers can only search: tokens and likes stay on the server. Plain `http://` is accepted only on a local network (private, loopback and CGNAT ranges, `.local`, single-label names); anything else needs `https://`. *Test connection* shows the server version and which sites have a key there.

The app only sends `q`, `sites`, `limit` and `page`. The server rejects other values of `price` (`all|free|paid`) or `sort` with HTTP 400, and filtering and sorting are done on the phone anyway.

## Sites (standalone mode)

| Site | Method | Needs |
|---|---|---|
| Thingiverse | official API, otherwise the site read in a WebView | App Token (optional) |
| Printables | unofficial GraphQL (`searchPrints2`) | nothing |
| MakerWorld, Thangs | results page read in an off-screen WebView | nothing (an anti-bot check can block it) |
| Cults | official GraphQL, Basic auth | username + API key |
| MyMiniFactory | official API v2 | API key |

Sites that need a key are skipped, with a notice, until one is saved (in server mode the key is the server's business). Keys are encrypted with an Android Keystore key (AES-256-GCM) and masked in error messages.

## Build

Toolchain: Android Studio with **AGP 9.4.0**, **Gradle 9.6.0**, JDK 17 or newer (the JDK bundled with Android Studio is fine), Compose BOM 2026.08.00, `compileSdk` 37 (Studio offers to install the SDK Platform 37), built-in Kotlin (no `kotlin-android` plugin). `minSdk` 26 (Android 8.0), `targetSdk` 36.

1. Open this folder in Android Studio. If there is no Gradle wrapper jar, let Studio sync, or run `gradle wrapper --gradle-version 9.6.0`.
2. Run on a device or emulator, or `./gradlew assembleDebug`.

A debug build is several times slower than a release one. To judge speed use *Build → Select Build Variant → release*.

Troubleshooting:

- *SDK location not found*: create `local.properties` next to `settings.gradle.kts` with `sdk.dir=/path/to/Android/Sdk` (Studio normally does it when it opens the project).
- *Invalid Gradle JDK configuration / Undefined java.home on gradle/config.properties*: Studio keeps the project's Gradle JDK in `gradle/config.properties`. Pick a JDK 17+ in *Settings → Build Tools → Gradle → Gradle JDK* (for example the embedded `jbr`), or add `java.home=/path/to/jdk` to that file. Both files are machine-specific and ignored by git.

## Signing a release

The `release` build type is signed with the debug key so that it runs straight from Android Studio. To distribute an APK, create your own key (*Build → Generate Signed App Bundle / APK*) and keep the keystore and its password **outside the repository**: without that key, users cannot update over your version. Increase `versionCode` and `versionName` in `app/build.gradle.kts` before each release.

## Security and robustness

- Keys: encrypted with an Android Keystore key; if the Keystore is unavailable they stay in memory only and Settings shows a warning. Backups are disabled.
- Network: responses capped at 5 MB, https to http redirects refused, calls cancelled together with the search.
- Data from sites and servers is sanitised: only http(s) links can be opened, thumbnails are upgraded to https (except from a local server).
- WebView reader (MakerWorld, Thangs, Thingiverse without token): https only, navigation limited to the site, no file access, no JavaScript bridge, Safe Browsing on, at most two WebViews kept in a pool and released after a minute of inactivity.

## Limits

- MakerWorld and Thangs are read from their web pages: an Android WebView is not the desktop app's headless Chrome, so these sites can be slower than the others or blocked by an anti-bot check, and a site redesign can break them.
- Not implemented (desktop only): likes and collections *on the sites* (Thingiverse, Printables), import of a library file, OAuth login, update check, console and logs. The library export uses the app's own JSON format, not necessarily the desktop app's `library.json`.
- Tested by the author on one device; other devices and Android versions may behave differently. Please open an issue with the error message shown in the app.

## Legal

Not affiliated with Thingiverse, Printables, MakerWorld, Thangs, Cults or MyMiniFactory. Respect the license of each model. Released under the GPL-3.0, like the main project (see `LICENSE`).
