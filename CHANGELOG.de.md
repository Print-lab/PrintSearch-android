# Änderungsprotokoll

[English](CHANGELOG.md) · [Français](CHANGELOG.fr.md) · **Deutsch**

## 0.6.0 (seit 0.5.0)

PrintSearch für Android zieht mit PrintSearch 0.6.0 gleich, soweit es auf einem Telefon sinnvoll ist.

### Neu

- **API-Schlüssel für einen PrintSearch-Server.** *Einstellungen → Mit einem PrintSearch-Server verbinden → API-Schlüssel.* Erstelle den Schlüssel auf dem Computer (*Einstellungen → API-Schlüssel und MCP*, PrintSearch 0.6.0 oder neuer) und gib ihn in der App ein: Das Telefon sucht dann als dein Konto, mit deinen eigenen Verbindungen, auch wenn der Server Konten hat, und der Schlüssel öffnet nichts anderes. Er wird als `Authorization: Bearer` gesendet, mit einem Android-Keystore-Schlüssel verschlüsselt, in Fehlermeldungen maskiert und nie exportiert. Ein Server vor 0.6.0 ignoriert ihn einfach.
- **Design.** *Einstellungen → Allgemein → Design:* System (Standard), hell oder dunkel.
- **Hauptfarbe.** *Einstellungen → Allgemein:* die sechs Farben der Desktop-App oder ein beliebiges `#rrggbb`. Die Farbe wird angepasst, damit sie auf dem Hintergrund lesbar bleibt (dieselbe Berechnung wie am Desktop), und die Schrift darauf wechselt bei Bedarf zwischen Weiß und Schwarz.
- **Schaltfläche Teilen** bei jedem Ergebnis: das Teilen-Menü des Systems mit Titel und Link.
- **Schalter** statt Kontrollkästchen für Ein/Aus-Einstellungen (Suchverlauf, Importoptionen, Bibliothek in einen Export einschließen). Kontrollkästchen bleiben für die Auswahl von Sammlungen in einer Liste.
- **Abgewählte Seiten bleiben abgewählt**, auch nach einem Neustart der App.

### Geändert

- Unter jedem Ergebnis sind **Öffnen**, **Sammlungen** und **Teilen** drei Symbolschaltflächen gleicher Breite. Die Textschaltfläche „Open“ wurde im zweispaltigen Raster auf einen Buchstaben pro Zeile gequetscht.
- Antwortet ein Server mit HTTP 401 oder 403, erscheint jetzt eine Meldung, was zu tun ist (API-Schlüssel erstellen und eingeben, oder auf dem Computer *Netzwerkzugriff* einschalten). Der Hilfetext der Servereinstellungen erklärt den API-Schlüssel.

### Nicht übernommen (nur Desktop)

- Der MCP-Server, das Anlegen von Konten und die Anmeldung per Passwort (der API-Schlüssel ersetzt sie für die Suche), die Schaltflächen Gefällt mir und Online-Sammlung samt Option zum Ausblenden sowie die einzeilige Anordnung der Seiten auf breiten Bildschirmen.

### Technik

- `versionName` 0.6.0, `versionCode` 6.
