# Kontolupe

Kostenlose Open-Source-App für Android, die dein comdirect-Konto und -Depot übersichtlich zeigt: Kontostände, Umsätze, Depot und später Budgets, Prognosen und eine Steuer-Übersicht.

> **Status: Etappe 1 (Anmeldung & Kern), noch nicht mit echtem Konto erprobt.** Einrichtungsassistent, Anmeldung per photoTAN-Push, Konten, Umsätze und Depotbestand; Zugangsdaten im Android Keystore, Schutz vor TAN-Sperre. Ohne Einrichtung lässt sich die App mit erfundenen Demo-Daten ansehen.

*English: Kontolupe is a free, open-source Android app for comdirect customers (Germany). The app is German-only for now.*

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

Jeder Push baut in GitHub Actions ein Test-APK. Es ist mit einem öffentlich bekannten Testschlüssel (`keystore/debug.jks`) signiert und **nur zum Ausprobieren** gedacht.

## Lizenz

[MIT](LICENSE)
