# Kontolupe

Kostenlose Open-Source-App für Android, die dein comdirect-Konto und -Depot übersichtlich zeigt: Kontostände, Umsätze, Depot, Budgets, Prognosen, Steuer-Übersicht und Postbox.

> **Status: Etappe 5 (Veröffentlichung) in Vorbereitung, Version 0.5.0.** Einrichtungsassistent, Anmeldung per photoTAN-Push, Konten, Umsätze und Depotbestand; Zugangsdaten im Android Keystore, Schutz vor TAN-Sperre. Bereich **Planung**: Ausgaben und Einnahmen nach Kategorie (mit eigenen Regeln), Monatsbudgets, Abo- und Vertrags-Radar, Kontostand-Prognose und Sparziele. Ohne Einrichtung lässt sich die App mit erfundenen Demo-Daten ansehen.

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

## Installation

**GitHub-Releases:** Unter [Releases](https://github.com/t0m5d1n3r/kontolupe/releases) liegt je Version ein signiertes `kontolupe-<Version>.apk` mit Prüfsumme `kontolupe-<Version>.apk.sha256`. Vor der Installation prüfen:

```sh
sha256sum -c kontolupe-0.5.0.apk.sha256                       # Linux/macOS
(Get-FileHash kontolupe-0.5.0.apk -Algorithm SHA256).Hash     # Windows (PowerShell), mit der .sha256-Datei vergleichen
```

Die Release-Notizen nennen außerdem den SHA-256 des Signaturzertifikats; Android prüft bei jedem Update, dass es gleich bleibt. Zum Installieren auf dem Handy „Installation aus unbekannten Quellen“ für Browser oder Dateimanager erlauben.

**Obtainium:** In [Obtainium](https://github.com/ImranR98/Obtainium) die Repo-Adresse `https://github.com/t0m5d1n3r/kontolupe` als App hinzufügen – dann kommen Updates direkt aus den GitHub-Releases.

**F-Droid:** Die Aufnahme ins F-Droid-Verzeichnis ist vorbereitet (siehe [`fdroid/`](fdroid/README.md)). Der Build ist reproduzierbar, F-Droid liefert also dasselbe signierte APK aus wie GitHub.

Die **Test-APKs** aus GitHub Actions (Artefakt `kontolupe-test-apk`) sind mit einem öffentlich bekannten Testschlüssel signiert und nur zum Ausprobieren gedacht; sie erscheinen als eigene App (Paketname mit `.debug`) neben der Release-Version.

## Haftungsausschluss

Kontolupe ist eine **inoffizielle** App und steht in keiner Verbindung zur comdirect bank AG oder Commerzbank AG. „comdirect“ ist eine Marke ihrer Inhaberin und wird hier nur beschreibend verwendet.

Die App wird „wie besehen“ ohne jede Gewähr bereitgestellt (siehe [Lizenz](LICENSE)). Alle Auswertungen – Kategorien, Budgets, Prognosen, Steuer-Übersicht, Vorabpauschale, Depotkennzahlen – sind Schätzungen ohne Gewähr und **keine Steuer-, Rechts- oder Anlageberatung**. Maßgeblich sind die Unterlagen der Bank und des Finanzamts. Für Sperren des Online-Banking-Zugangs, Datenverluste oder Schäden aus der Nutzung wird keine Haftung übernommen, soweit gesetzlich zulässig.

*English: Kontolupe is an **unofficial** app and is not affiliated with comdirect bank AG or Commerzbank AG; "comdirect" is used only descriptively. The app is provided "as is" without warranty (see [license](LICENSE)). All figures – categories, budgets, forecasts, tax overview, portfolio metrics – are estimates and **not tax, legal or investment advice**. To the extent permitted by law, no liability is accepted for blocked online-banking access, data loss or other damage arising from its use.*

Datenschutz: siehe [PRIVACY.md](PRIVACY.md) (Deutsch/English).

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

Jeder Push baut in GitHub Actions ein Test-APK. Es ist mit einem öffentlich bekannten Testschlüssel (`keystore/debug.jks`) signiert und **nur zum Ausprobieren** gedacht. Der Lauf der Oberflächentests erzeugt außerdem Bildschirmfotos aus dem Demo-Modus (Artefakt `store-screenshots`, Deutsch und Englisch).

## Release bauen

`./gradlew :app:assembleRelease` baut ohne weitere Angaben ein **unsigniertes** APK (`app-release-unsigned.apk`) – so baut auch F-Droid. Signiert wird nur, wenn alle vier Werte als Umgebungsvariable oder Gradle-Property (z. B. in `~/.gradle/gradle.properties`, nie im Repo) gesetzt sind:

| Variable | Inhalt |
|---|---|
| `KONTOLUPE_KEYSTORE` | Pfad zur Keystore-Datei (`.jks`) |
| `KONTOLUPE_KEYSTORE_PASSWORD` | Passwort des Keystores |
| `KONTOLUPE_KEY_ALIAS` | Alias des Schlüssels |
| `KONTOLUPE_KEY_PASSWORD` | Passwort des Schlüssels |

**Schlüssel einmalig erzeugen** (fragt die Passwörter selbst ab; bei PKCS12 ist das Schlüssel-Passwort gleich dem Keystore-Passwort). Die Datei außerhalb des Repos aufbewahren und sicher sichern – ohne sie lassen sich keine Updates mehr signieren:

```sh
keytool -genkeypair -v -storetype PKCS12 -keystore kontolupe-release.jks -alias kontolupe -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Kontolupe"
```

**GitHub-Release:** Der Workflow [`release.yml`](.github/workflows/release.yml) startet bei einem Tag `v*` (z. B. `v0.5.0`, muss zu `versionName` passen), führt Tests und Lint aus, baut und signiert das APK, prüft die Signatur mit `apksigner` und legt ein Release mit APK, `.sha256` und den Änderungshinweisen aus `fastlane/metadata/android/*/changelogs/<versionCode>.txt` an. Dafür braucht das Repo diese **Actions-Secrets**:

| Secret | Inhalt |
|---|---|
| `KONTOLUPE_KEYSTORE_BASE64` | Keystore-Datei als Base64 |
| `KONTOLUPE_KEYSTORE_PASSWORD` | Passwort des Keystores |
| `KONTOLUPE_KEY_ALIAS` | `kontolupe` (bzw. der gewählte Alias) |
| `KONTOLUPE_KEY_PASSWORD` | Passwort des Schlüssels (bei PKCS12 = Keystore-Passwort) |

```sh
base64 -w0 kontolupe-release.jks | gh secret set KONTOLUPE_KEYSTORE_BASE64     # Linux
gh secret set KONTOLUPE_KEYSTORE_PASSWORD                                       # fragt den Wert ab
```

Unter Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("kontolupe-release.jks")) | gh secret set KONTOLUPE_KEYSTORE_BASE64`.

Fehlt ein Secret, bricht der Workflow mit einer Meldung ab, welche fehlen.

## Lizenz

[MIT](LICENSE)
