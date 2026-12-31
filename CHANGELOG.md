# Changelog

**English** · [Français](CHANGELOG.fr.md) · [Deutsch](CHANGELOG.de.md)

## 0.6.0 (since 0.5.0)

PrintSearch for Android catches up with PrintSearch 0.6.0 for everything that applies to a phone.

### Added

- **API key for a PrintSearch server.** *Settings → Connect to a PrintSearch server → API key.* Create the key on the computer (*Settings → API key and MCP*, PrintSearch 0.6.0 or later) and enter it in the app: the phone then searches as your account, with your own connections, even when the server has accounts, and the key opens nothing else. It is sent as `Authorization: Bearer`, encrypted with an Android Keystore key, masked in error messages and never exported. A server older than 0.6.0 simply ignores it.
- **Theme.** *Settings → General → Theme:* system (default), light or dark.
- **Main colour.** *Settings → General:* the six colours of the desktop app or any `#rrggbb`. The colour is adapted to stay readable on the background, with the same calculation as the desktop app, and the text drawn on it switches between white and black.
- **Share button** on every result: the system share sheet with the title and the link.
- **Switches** instead of checkboxes for on/off settings (search history, import options, include the library in an export). Checkboxes remain for choosing collections in a list.
- **Unticked sites stay unticked** after the app is restarted.

### Changed

- Under each result, **Open**, **Collections** and **Share** are three icon buttons of equal width. The text button "Open" was squeezed to one letter per line in the two-column grid.
- A server that answers HTTP 401 or 403 now gets a message that says what to do (create and enter an API key, or turn on *Network access* on the computer). The help text of the server settings explains the API key.

### Not included (desktop only)

- The MCP server, creating accounts and signing in with a password (the API key replaces it for searching), the Like and online Collection buttons and the option to hide them, and the one-line layout of the sites on wide screens.

### Technical

- `versionName` 0.6.0, `versionCode` 6.
