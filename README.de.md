# PrintSearch für Android

[English](README.md) · [Français](README.fr.md) · **Deutsch**

Native Android-Begleiter von [PrintSearch](https://github.com/Print-lab/PrintSearch): eine Suchleiste für 3D-Druck-Modelle auf **Thingiverse, Printables, MakerWorld, Thangs, Cults und MyMiniFactory** und, im **Lasermodus**, für Dateien zum Laserschneiden und Gravieren auf **MakerWorld Laser, Atomm und Cults**. Kotlin + Jetpack Compose, GPL-3.0.

Oberfläche, Farben (hell und dunkel), Texte (Englisch, Französisch, Deutsch) und Seiten-Icons stammen aus der `web/index.html` der Desktop-App; die Anbieter sind Portierungen ihrer `src/providers`. Die App wurde mit Hilfe einer KI entwickelt und von ihrem Autor auf einem echten Gerät getestet (Debug- und signierter Release-Build).

## Funktionen

- Suche auf allen sechs Seiten gleichzeitig; die Ergebnisse erscheinen Seite für Seite, abwechselnd gemischt, sobald jede antwortet.
- **Lasermodus** (PrintSearch 0.5.0): Ein Schalter *3D-Druck / Laser* neben der Suchleiste sucht Dateien zum Laserschneiden und Gravieren (SVG, DXF…) im Bereich „Laser & Cut Models“ von MakerWorld, auf Atomm und auf Cults (er nutzt denselben Schlüssel wie im 3D-Modus, und die Laser-Treffer entstehen, indem die Wörter „laser cut“ an deine angehängt werden). Die Wahl wird gemerkt; Favoriten und Sammlungen funktionieren in beiden Modi.
- Filter: Seiten, Preis (alle / kostenlos / kostenpflichtig), Sortierung (Relevanz / Likes / Downloads), Mindestanzahl Likes und Downloads, Ergebnisse pro Seite (6 bis 100). Sie liegen in einem Bottom Sheet mit großen Touch-Flächen; die Anzahl aktiver Filter steht auf der Schaltfläche. Ein Filterwechsel braucht nie eine neue Anfrage.
- **Favoriten (★) und Sammlungen**, wie in PrintSearch 0.3.5: Jede Karte hat eine ★- und eine 📁-Schaltfläche, um das Modell in eine oder mehrere eigene Sammlungen zu legen (direkt neu anlegbar). Die Seite **★ Meine Bibliothek** (neben den Einstellungen) listet Favoriten und jede Sammlung, mit Filterfeld, Umbenennen / Löschen, *Aus dieser Sammlung entfernen* und einer Schaltfläche **Exportieren (JSON)**. Alles wird auf dem Telefon gespeichert (`library.json`, bis zu 10.000 Modelle und 200 Sammlungen), behält Titel, Autor, Bild, Preis und Zähler vom Zeitpunkt des Speicherns und ist offline lesbar. Es funktioniert in beiden Suchmodi.
- **Einführung beim ersten Start** (vier kurze Seiten, wie in der Desktop-App), in den Einstellungen erneut abrufbar, und **Einstellungen exportieren (JSON)**: Suchmodus, Serveradresse, Verlaufseinstellung, Sprache und welche Seiten einen Schlüssel haben; Schlüssel und Suchverlauf werden nie exportiert, die Bibliothek nur, wenn du das Kästchen ankreuzt.
- **Einstellungen importieren** (PrintSearch 0.5.0): *Einstellungen → Einstellungen importieren* liest eine Datei, die vom Export dieser App oder von PrintSearch auf einem Computer geschrieben wurde. Die Datei wird zuerst geprüft, und du bestätigst, was importiert wird: Verbindungsschlüssel (Thingiverse, Cults, MyMiniFactory), Favoriten und Sammlungen (zu deinen hinzugefügt, nichts wird gelöscht oder umsortiert), Sprache, Verlaufseinstellung und Suchmodus. Der Export dieser App nutzt jetzt dasselbe Dateiformat wie der des Computers (Einstellungsformat 2 und `library.json`, wie es die Desktop-App schreibt), die Dateien können also in beide Richtungen wandern; Schlüssel schreibt diese App nie.
- **Aussehen** (PrintSearch 0.6.0): *Einstellungen → Allgemein* bietet ein Design (System, hell oder dunkel), eine Hauptfarbe (die sechs Farben der Desktop-App oder ein beliebiges `#rrggbb`, so angepasst, dass sie auf dem Hintergrund lesbar bleibt) und Schalter statt Kontrollkästchen für Ein/Aus-Einstellungen. Jedes Ergebnis hat eine Schaltfläche **Teilen** (das Teilen-Menü des Systems mit Titel und Link), und abgewählte Seiten bleiben nach einem Neustart abgewählt.
- Suchverlauf (optional, löschbar), Ergebnis-Cache für 10 Minuten, Paginierung mit „Mehr laden“.
- Helles und dunkles Design nach Systemeinstellung, gleiche Farbpalette wie die Desktop-App.
- Sprache in den Einstellungen wählbar auf jeder Android-Version: Englisch, Französisch oder Deutsch (oder die Systemsprache).
- Zwei Suchmodi, siehe unten.

## Suchmodi (Einstellungen)

- **Auf diesem Telefon suchen**: Die App fragt die Seiten selbst ab.
- **Mit einem PrintSearch-Server verbinden**: Die App ruft `GET /api/search` deines PrintSearch-Servers auf (Desktop-App oder headless). Auf dem Telefon sind keine Schlüssel nötig, es werden die Schlüssel und der Browser des Servers verwendet. Öffne mit PrintSearch 0.4.0 oder neuer auf dem Server *Einstellungen → Netzwerkzugriff*, schalte ihn ein und gib die angezeigte Adresse in der App ein (ältere Versionen und Server ohne Bildschirm: PrintSearch mit `PRINTSEARCH_BIND=0.0.0.0` starten und die vom Telefon verwendete Adresse zu `PRINTSEARCH_ALLOWED_HOSTS` hinzufügen). **Konten und API-Schlüssel:** Hat der Server Konten, sind andere Rechner Gäste, die nur suchen dürfen. Erstelle mit PrintSearch 0.6.0 oder neuer auf dem Computer einen API-Schlüssel (*Einstellungen → API-Schlüssel und MCP*) und gib ihn in der App ein (*Einstellungen → Mit einem PrintSearch-Server verbinden → API-Schlüssel*): Das Telefon sucht dann als dein Konto, mit deinen eigenen Verbindungen, und der Schlüssel öffnet nichts anderes. Er wird auf dem Telefon verschlüsselt und nie exportiert. Ohne Schlüssel muss ein Administrator dem Netzwerk die Suche ohne Konto erlauben. Der Port des Servers (8787) ist fest und kann in der App weggelassen werden. Andere Rechner dürfen nur suchen: Tokens und Likes bleiben auf dem Server. Einfaches `http://` wird nur im lokalen Netzwerk akzeptiert (private, Loopback- und CGNAT-Bereiche, `.local`, Namen ohne Punkt); sonst ist `https://` erforderlich. *Verbindung testen* zeigt die Serverversion und welche Seiten dort einen Schlüssel haben.

Die App sendet nur `q`, `sites`, `limit` und `page`. Der Server lehnt andere Werte für `price` (`all|free|paid`) oder `sort` mit HTTP 400 ab; Filtern und Sortieren geschieht ohnehin auf dem Telefon.

## Seiten (Standalone-Modus)

| Seite | Methode | Voraussetzung |
|---|---|---|
| Thingiverse | offizielle API, sonst die Seite in einer WebView | App Token (optional) |
| Printables | inoffizielles GraphQL (`searchPrints2`) | nichts |
| MakerWorld, Thangs | Ergebnisseite in einer WebView ohne Bildschirm gelesen | nichts (eine Bot-Prüfung kann blockieren) |
| Cults | offizielles GraphQL, Basic-Auth | Benutzername + API-Schlüssel |
| MyMiniFactory | offizielle API v2 | API-Schlüssel |
| MakerWorld Laser, Atomm | Ergebnisseite in einer WebView ohne Bildschirm gelesen (Lasermodus) | nichts |
| Cults Laser | das Cults-GraphQL mit angehängtem „laser cut“ (Lasermodus) | derselbe Schlüssel wie Cults |

Seiten mit Schlüssel werden mit einem Hinweis übersprungen, bis ein Schlüssel gespeichert ist (im Servermodus ist der Schlüssel Sache des Servers). Schlüssel werden mit einem Android-Keystore-Schlüssel (AES-256-GCM) verschlüsselt und in Fehlermeldungen maskiert.

## Build

Toolchain: Android Studio mit **AGP 9.4.0**, **Gradle 9.6.0**, JDK 17 oder neuer (das in Android Studio enthaltene JDK genügt), Compose BOM 2026.08.00, `compileSdk` 37 (Studio bietet die Installation der SDK Platform 37 an), eingebautes Kotlin (kein `kotlin-android`-Plugin). `minSdk` 26 (Android 8.0), `targetSdk` 36.

1. Diesen Ordner in Android Studio öffnen. Fehlt die Gradle-Wrapper-JAR, Studio synchronisieren lassen oder `gradle wrapper --gradle-version 9.6.0` ausführen.
2. Auf einem Gerät oder Emulator starten, oder `./gradlew assembleDebug`.

Ein Debug-Build ist um ein Vielfaches langsamer als ein Release-Build. Zum Beurteilen der Geschwindigkeit *Build → Select Build Variant → release* wählen.

Fehlerbehebung:

- *SDK location not found*: `local.properties` neben `settings.gradle.kts` anlegen mit `sdk.dir=/pfad/zu/Android/Sdk` (Studio macht das normalerweise beim Öffnen des Projekts).
- *Invalid Gradle JDK configuration / Undefined java.home on gradle/config.properties*: Studio speichert das Gradle-JDK des Projekts in `gradle/config.properties`. Ein JDK 17+ unter *Einstellungen → Build Tools → Gradle → Gradle JDK* wählen (z. B. das eingebettete `jbr`) oder `java.home=/pfad/zum/jdk` in diese Datei eintragen. Beide Dateien sind rechnerspezifisch und von git ignoriert.

## Release signieren

Der Build-Typ `release` ist mit dem Debug-Schlüssel signiert, damit er direkt aus Android Studio startet. Zum Verteilen einer APK einen eigenen Schlüssel erstellen (*Build → Generate Signed App Bundle / APK*) und Keystore samt Passwort **außerhalb des Repositorys** aufbewahren: Ohne diesen Schlüssel können Nutzer nicht über deine Version hinweg aktualisieren. Vor jeder Veröffentlichung `versionCode` und `versionName` in `app/build.gradle.kts` erhöhen.

## Sicherheit und Robustheit

- Schlüssel: mit einem Android-Keystore-Schlüssel verschlüsselt; ist der Keystore nicht verfügbar, bleiben sie nur im Arbeitsspeicher und die Einstellungen zeigen eine Warnung. Backups sind deaktiviert.
- Netzwerk: Antworten auf 5 MB begrenzt, Weiterleitungen von https auf http abgelehnt, Aufrufe werden mit der Suche abgebrochen.
- Daten von Seiten und Servern werden bereinigt: Nur http(s)-Links lassen sich öffnen, Vorschaubilder werden auf https hochgestuft (außer von einem lokalen Server).
- WebView-Leser (MakerWorld, Thangs, Thingiverse ohne Token): nur https, Navigation auf die Seite beschränkt, kein Dateizugriff, keine JavaScript-Brücke, Safe Browsing aktiv, höchstens zwei WebViews in Reserve, die nach einer Minute Inaktivität freigegeben werden.

## Grenzen

- MakerWorld und Thangs werden aus ihren Webseiten gelesen: Eine Android-WebView ist nicht das Headless-Chrome der Desktop-App, daher können diese Seiten langsamer sein als die anderen oder von einer Bot-Prüfung blockiert werden, und ein Redesign der Seite kann sie kaputt machen.
- Nicht implementiert (nur Desktop): Anlegen von Konten für mehrere Personen und Anmeldung per Passwort (der API-Schlüssel ersetzt sie für die Suche), der MCP-Server, Verwaltung des Netzwerkzugriffs, Likes und Sammlungen *auf den Seiten* (Thingiverse, Printables), Import einer einzelnen `library.json` (nimm eine Einstellungsdatei), OAuth-Anmeldung, Update-Prüfung, Konsole und Protokolle sowie die Umgebungsvariable, die die Atomm-Suche auf eine andere Adresse umleitet.
- Vom Autor auf einem einzigen Gerät getestet; andere Geräte und Android-Versionen können sich anders verhalten. Bitte ein Issue mit der in der App angezeigten Fehlermeldung eröffnen.

## Rechtliches

Nicht verbunden mit Thingiverse, Printables, MakerWorld, Thangs, Cults oder MyMiniFactory. Beachte die Lizenz jedes Modells. Veröffentlicht unter der GPL-3.0, wie das Hauptprojekt (siehe `LICENSE`).
