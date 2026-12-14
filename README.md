# Kontolupe

Kostenlose Open-Source-App für Android, die dein comdirect-Konto und -Depot übersichtlich zeigt: Kontostände, Umsätze, Depot, Budgets, Prognosen, Steuer-Übersicht und Postbox.

> **Status: Etappe 4 (Feinschliff), Depot/Steuern/Postbox noch nicht mit echtem Konto erprobt.** Einrichtungsassistent, Anmeldung per photoTAN-Push, Konten, Umsätze und Depotbestand; Zugangsdaten im Android Keystore, Schutz vor TAN-Sperre. Bereich **Planung**: Ausgaben und Einnahmen nach Kategorie (mit eigenen Regeln), Monatsbudgets, Abo- und Vertrags-Radar, Kontostand-Prognose und Sparziele. Ohne Einrichtung lässt sich die App mit erfundenen Demo-Daten ansehen.

### Neu in Etappe 4

- **Umsätze:** Suche (Name, Verwendungszweck, Betrag, IBAN, Kategorie), Filter nach Zeitraum, Konto, Kategorie und Richtung mit Summenzeile, Detailansicht je Buchung (Mandatsreferenz, Gläubiger-ID usw.) und **Kategorie ändern**: Die App schlägt einen Suchbegriff vor und legt daraus eine eigene Regel an, die auch künftige Umsätze zuordnet.
- **Export:** angezeigte Umsätze als CSV (Excel) oder PDF, unter „Mehr“ außerdem alle Umsätze und der Depotbestand als CSV – jeweils über das Teilen-Menü.
- **Übersicht:** die wichtigsten Hinweise aus dem Radar (Preiserhöhungen, Doppelabbuchungen …) direkt auf der Startseite.
- **Mehr:** Design hell/dunkel/wie das System und Systemfarben (Material You) an/aus, **Hilfe & häufige Fragen** (offline), Über-Seite mit Datenschutz, Haftungsausschluss und Lizenzen.
- **Einrichtungsassistent** mit eigenen Illustrationen (hell und dunkel, erzeugt von `tools/illustrations.mjs`).
- **Barrierefreiheit:** Beträge bleiben auch bei 200 % Schrift vollständig lesbar, Überschriften und Zeilen für TalkBack aufbereitet, Kontraste der eigenen Farben automatisch geprüft. Lange Listen (getestet mit 5000 Buchungen) werden im Hintergrund berechnet.

### Neu in Etappe 3

- **Depot:** Gewinn/Verlust je Position (mit Kurs und Einstandswert), Dividenden- und Zinskalender mit erwarteten Terminen, Freistellungsauftrag, geschätzte Vorabpauschale je Fonds, Bank- und Depotkosten sowie Aufteilung nach Art, Region und Branche mit Zielverteilung und Umschicht-Hinweisen.
- **Steuern** (unter „Mehr“): Zahlungen nach steuerlichen Bereichen mit Anlage und Summe, Beleg-Checkliste mit Profil („Was trifft auf dich zu?“), Kapitalerträge und Freistellungsauftrag. Export als CSV oder als **Steuer-Paket** (ZIP mit PDF-Übersicht, CSV, LIESMICH und den steuerrelevanten Postbox-Dokumenten) über das Teilen-Menü.
- **Postbox** (unter „Mehr“): Dokumente von comdirect durchsuchen und filtern, PDFs direkt in der App ansehen, teilen oder mit einer anderen App öffnen. Abgerufen wird nur über die bestehende Sitzung – die App fordert dafür keine zusätzliche TAN an. Dateien liegen nur kurz im App-Cache und werden beim Sperren gelöscht.

Die Berechnungen stammen 1:1 aus der Finance Console und werden mit Vergleichstests gegen deren Ergebnisse geprüft (`tools/web-expected.mjs`). Ohne Gewähr, keine Steuerberatung.

*English: Kontolupe is a free, open-source Android app for comdirect customers (Germany). The app is available in 12 languages.*

## Grundsätze

- **Kostenlos, ohne Werbung, ohne Tracking.** Keine Google Play Services, kein Firebase, keine Analyse- oder Absturzdienste.
- **Deine Daten bleiben auf deinem Handy.** Die App spricht nur mit der Bank, nie mit einem Server des Entwicklers.
- **Freigabe wie gewohnt:** Die Anmeldung wird per photoTAN-App (Push) bestätigt.
- **Nur lesen.** Kontolupe kann kein Geld überweisen und keine Wertpapiere handeln.
- **Schutz vor Zugangssperren:** Die App fordert TANs sparsam an und warnt, bevor die Bank den Zugang sperren könnte.

Kontolupe ist eine **inoffizielle** App und steht in keiner Verbindung zur comdirect bzw. Commerzbank AG.

## Technik

- Kotlin Multiplatform: gemeinsamer Kern (`core/`) für Android und später iPhone
- Android-Oberfläche mit Jetpack Compose und Material 3 (`app/`), ab Android 8.0
- Schwesterprojekt für den PC/Server: [Finance Console](https://github.com/t0m5d1n3r/finance-console)

## Selbst bauen

Voraussetzungen: JDK 17 oder neuer und das Android-SDK (am einfachsten über Android Studio).

```sh
./gradlew :core:allTests        # Tests des gemeinsamen Kerns
./gradlew :app:assembleDebug    # Test-APK unter app/build/outputs/apk/debug/
```

Vergleichswerte und übersetzte Texte kommen aus der Finance Console (Pfad zum Klon angeben):

```sh
node tools/web-expected.mjs ../finance-console > core/src/commonTest/kotlin/io/github/t0m5d1n3r/kontolupe/core/insights/WebExpected.kt
node tools/web-strings.mjs ../finance-console   # values*/strings_web.xml und WebTexts.kt
```

Jeder Push baut in GitHub Actions ein Test-APK. Es ist mit einem öffentlich bekannten Testschlüssel (`keystore/debug.jks`) signiert und **nur zum Ausprobieren** gedacht.

## Lizenz

[MIT](LICENSE)
