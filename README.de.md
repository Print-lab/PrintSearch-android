# PrintSearch für Android

[English](README.md) · [Français](README.fr.md) · **Deutsch**

Native Android-Begleiter von [PrintSearch](https://github.com/Print-lab/PrintSearch): eine Suchleiste für 3D-Druck-Modelle auf **Thingiverse, Printables, MakerWorld, Thangs, Cults und MyMiniFactory**. Kotlin + Jetpack Compose, GPL-3.0. Die App-Sprache lässt sich in den Einstellungen auf jeder Android-Version wählen (Englisch, Französisch, Deutsch). Oberfläche, Farben (hell/dunkel), Texte und Seiten-Icons stammen aus der `web/index.html` der Desktop-App; die Anbieter sind Portierungen ihrer `src/providers`.

> Mit Hilfe einer KI programmiert. **Noch nicht kompiliert oder auf einem Gerät getestet.** Nicht mit den Seiten verbunden; beachte die Lizenz jedes Modells.

## Build

Toolchain: Android Studio mit **AGP 9.4.0**, **Gradle 9.6.0**, JDK 17 oder neuer (das in Android Studio enthaltene JDK genügt), Compose BOM 2026.08.00, `compileSdk` 37 (Studio bietet die Installation der SDK Platform 37 an), eingebautes Kotlin (kein `kotlin-android`-Plugin).

1. Diesen Ordner in Android Studio öffnen. Fehlt die Gradle-Wrapper-JAR, Studio synchronisieren lassen oder `gradle wrapper --gradle-version 9.6.0` ausführen.
2. Auf einem Gerät/Emulator starten (Android 8.0+) oder `./gradlew assembleDebug`.
3. Die Datei `LICENSE` (GPL-3.0) aus dem Hauptrepository in diesen Ordner kopieren.

Leistung: Ein **Debug**-Build ist um ein Vielfaches langsamer als ein Release-Build (keine Optimierung, Compose-Debug-Overhead). Zum Beurteilen der Startgeschwindigkeit *Build → Select Build Variant → release* wählen (mit dem Debug-Schlüssel signiert, startet direkt aus Studio).

### „Invalid Gradle JDK configuration found / Undefined java.home on gradle/config.properties“

Android Studio speichert das Gradle-JDK eines Projekts in `gradle/config.properties` (`java.home=...`, rechnerspezifisch, von git ignoriert). Die Warnung bedeutet, dass in dieser Datei `java.home` fehlt. Zwei Möglichkeiten:

- *Einstellungen → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK*: ein JDK 17+ wählen (z. B. das eingebettete `jbr`) und synchronisieren; Studio schreibt die Datei neu; oder
- `gradle/config.properties` bearbeiten und die Zeile `java.home=/pfad/zum/jdk` hinzufügen (unter Linux liegt das mit Studio gelieferte JDK meist in `<Android-Studio-Ordner>/jbr`).

## Zwei Suchmodi (Einstellungen)

- **Auf diesem Telefon suchen**: Die App fragt die Seiten selbst ab.
- **Mit einem PrintSearch-Server verbinden**: Die App ruft `GET /api/search` deines Servers auf (Desktop-App oder headless). Auf dem Telefon sind keine Schlüssel nötig. Starte PrintSearch auf dem Server mit `PRINTSEARCH_BIND=0.0.0.0` und füge die vom Telefon verwendete Adresse zu `PRINTSEARCH_ALLOWED_HOSTS` hinzu; der Port ist fest (8787) und kann in der App weggelassen werden. Andere Rechner dürfen nur suchen, Tokens und Likes bleiben auf dem Server. Einfaches `http://` wird nur im lokalen Netzwerk akzeptiert.

Die App sendet nur `q`, `sites`, `limit` und `page`: Der Server lehnt jeden anderen Wert für `price` (`all|free|paid`) oder `sort` mit HTTP 400 ab; Filtern und Sortieren geschieht ohnehin auf dem Telefon.

## Seiten (Standalone-Modus)

| Seite | Methode | Voraussetzung |
|---|---|---|
| Thingiverse | offizielle API, sonst die Seite in einer WebView | App Token (optional) |
| Printables | inoffizielles GraphQL (`searchPrints2`) | nichts |
| MakerWorld, Thangs | Ergebnisseite in einer WebView ohne Bildschirm gelesen | nichts (eine Bot-Prüfung kann blockieren) |
| Cults | offizielles GraphQL, Basic-Auth | Benutzername + API-Schlüssel |
| MyMiniFactory | offizielle API v2 | API-Schlüssel |

Seiten mit Schlüssel werden mit einem Hinweis übersprungen, bis ein Schlüssel gespeichert ist. Schlüssel werden mit einem Android-Keystore-Schlüssel verschlüsselt und in Fehlermeldungen maskiert.

## Sicherheit und Robustheit

- Schlüssel: mit einem Android-Keystore-Schlüssel verschlüsselt (AES-256-GCM; die veraltete Bibliothek security-crypto wird nicht mehr verwendet, daher müssen mit Version 0.1 gespeicherte Schlüssel neu eingegeben werden); ist der Keystore nicht verfügbar, bleiben sie im Arbeitsspeicher und die Einstellungen zeigen eine Warnung. Backups sind deaktiviert.
- Netzwerk: Antworten auf 5 MB begrenzt, Weiterleitungen https→http abgelehnt, Aufrufe werden mit der Suche abgebrochen; `http://`-Server nur in privaten/Loopback/CGNAT-Bereichen, `.local` oder Namen ohne Punkt.
- Daten von Seiten/Servern werden bereinigt: Nur http(s)-Links werden geöffnet; Vorschaubilder werden auf https hochgestuft (außer bei lokalem Server).
- WebView-Leser: nur https, Navigation auf die Seite beschränkt, kein Dateizugriff, keine JS-Brücke, Safe Browsing aktiv.
- Ergebnisse werden 10 Minuten zwischengespeichert (60 Einträge); *Einstellungen → Erweitert* leert den Cache.

## Nicht verifiziert

- Nichts wurde kompiliert oder auf einem Gerät ausgeführt.
- Der WebView-Leser (MakerWorld, Thangs, Thingiverse-Fallback) übernimmt das Extraktionsskript des Desktops, aber eine Android-WebView ist kein Chrome ohne Oberfläche: Layout, verzögertes Laden und Bot-Prüfungen können sich anders verhalten.
- Nicht implementiert: Like / Sammlung, OAuth-Anmeldung, Update-Prüfung, Konsole und Protokolle.
