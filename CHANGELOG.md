# Änderungen

Alle nennenswerten Änderungen an Kontolupe. Versionsnummern nach [SemVer](https://semver.org/lang/de/);
der `versionCode` der App steht in Klammern. Kurzfassungen für F-Droid liegen unter
`fastlane/metadata/android/<Sprache>/changelogs/<versionCode>.txt`.

## [0.5.1] (6) – unveröffentlicht

- Behoben: Nach der Freigabe in der photoTAN-App kam manchmal „Keine Verbindung zur comdirect“, obwohl die Anmeldung geklappt hatte. Lesende Abrufe werden nach einem Verbindungsabbruch jetzt einmal wiederholt; Anmeldung und TAN-Schritte weiterhin nie.

## [0.5.0] (5) – 2026-12-14

Erste öffentliche Version.

- Signierte Release-APKs auf GitHub mit SHA-256-Prüfsumme (Workflow „Release“, Schlüssel nur in GitHub-Secrets)
- Vorbereitung für F-Droid: Beschreibungen, Icon und Änderungshinweise in `fastlane/`, Entwurf der Metadatei in `fdroid/`
- Reproduzierbarer Build: keine Git- und Abhängigkeits-Metadaten im APK
- Datenschutzerklärung (`PRIVACY.md`, Deutsch/Englisch) und Haftungsausschluss im README
- Bildschirmfotos aus dem Demo-Modus werden in der CI erzeugt

## [0.4.0] (4) – 2026-12-14

- Umsätze: Suche, Filter mit Summenzeile, Details je Buchung, Kategorie ändern (legt eine eigene Regel an)
- Export als CSV oder PDF; unter „Mehr“ alle Umsätze und Depotbestand als CSV
- Radar-Hinweise auf der Übersicht
- Design hell/dunkel/wie das System und Systemfarben
- Hilfe & häufige Fragen, Über-Seite mit Datenschutz, Haftungsausschluss und Lizenzen
- Eigene Illustrationen im Einrichtungsassistenten
- Barrierefreiheit: große Schrift, TalkBack-Überschriften, geprüfte Kontraste
- Zurück-Taste und -Pfeil gehen den Verlauf zurück, statt die App zu verlassen
- Deutsche Texte duzen durchgehend

## [0.3.0] (3) – 2026-12-13

- Depot: Gewinn/Verlust je Position, Dividenden- und Zinskalender, Freistellungsauftrag, Vorabpauschale, Kosten, Aufteilung
- Steuer-Übersicht mit Beleg-Checkliste, Export als CSV und Steuer-Paket (ZIP mit PDF)
- Postbox: Dokumente durchsuchen, ansehen und teilen (ohne zusätzliche TAN)

## [0.2.0] (2) – 2026-12-12 bis 2026-12-13

- Einrichtungsassistent für den comdirect-Entwicklerzugang
- Anmeldung per photoTAN-Push, TAN-Sperrschutz
- Zugangsdaten verschlüsselt im Android Keystore
- Konten, Umsätze und Depotbestand mit echten Daten
- 12 Sprachen mit Sprachauswahl in der App; dunkler Modus korrigiert
- Bereich „Planung“: Kategorien mit eigenen Regeln, Monatsbudgets, Abo- und Vertrags-Radar, Kontostand-Prognose, Sparziele
- Berechnungen 1:1 aus der Finance Console, mit Vergleichstests abgesichert

## [0.1.0] (1) – 2026-12-12

- Grundgerüst (Kotlin Multiplatform, Jetpack Compose) mit Demo-Übersicht aus Beispieldaten
