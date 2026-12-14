# Datenschutzerklärung / Privacy Policy

[Deutsch](#deutsch) · [English](#english)

Stand / Last updated: 2026-12-14 (Version 0.5.0)

---

## Deutsch

**Kurz:** Kontolupe sammelt keine Daten. Es gibt keinen Server des Entwicklers, kein Konto bei uns, keine Werbung, keine Analyse und keine Tracker.

### Verantwortlich

Kontolupe ist ein kostenloses Open-Source-Projekt. Der Entwickler betreibt keinen Dienst, über den deine Daten laufen, und erhält keine Daten aus der App. Kontakt: kontolupe@2csystems.de

### Welche Daten verarbeitet die App?

- **Bankdaten** (Konten, Umsätze, Depot, Postbox-Dokumente): Die App ruft sie direkt bei der comdirect ab und speichert sie verschlüsselt auf deinem Gerät. Postbox-Dokumente liegen nur kurz im App-Cache und werden beim Sperren gelöscht.
- **Zugangsdaten:** Zugangsnummer, PIN sowie Client-ID und Client-Secret des Entwicklerzugangs werden verschlüsselt auf dem Gerät abgelegt; der Schlüssel liegt im Android Keystore und ist an deine Displaysperre gebunden.
- **TAN:** Die Freigabe erteilst du in der photoTAN-App; die App sieht dabei keine TAN. Nur falls die Bank statt der Push-Freigabe eine photoTAN-Grafik oder SMS-TAN schickt, tippst du die TAN in der App ein. Sie wird direkt an die comdirect gesendet und nicht gespeichert.
- **Anmelde-Tokens** der comdirect liegen nur im Arbeitsspeicher und verfallen spätestens beim Schließen der App.
- **Deine Planung** (Kategorie-Regeln, Budgets, Sparziele, Steuerprofil) wird verschlüsselt auf dem Gerät gespeichert; Sprache und Design in den privaten App-Einstellungen.

### An wen werden Daten übermittelt?

Ausschließlich an die comdirect (`api.comdirect.de`, nur verschlüsselt per HTTPS, nur mit vom System vertrauten Zertifikaten), um deine eigenen Daten abzurufen. Andere Adressen kann die App technisch nicht erreichen. Es gibt keine Übermittlung an den Entwickler oder an Dritte. Für die Verarbeitung bei der comdirect gilt deren eigene Datenschutzerklärung.

Nur wenn **du** etwas teilst (z. B. CSV-/PDF-Export, Steuer-Paket, Postbox-Dokument), übergibt Android die Datei an die App, die du im Teilen-Menü auswählst.

### Keine Analyse, keine Werbung

Die App enthält keine Werbung, keine Analyse- oder Absturzberichts-Dienste, keine Google Play Services und kein Firebase.

### Berechtigungen

| Berechtigung | Wozu |
|---|---|
| `INTERNET` | Verbindung zur comdirect REST API |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | Entsperren per Fingerabdruck/Gesicht oder Geräte-PIN (aus der AndroidX-Biometric-Bibliothek) |
| `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | interne Schutzberechtigung von AndroidX, nur für die App selbst |

Keine Berechtigungen für Kontakte, Standort, Kamera, Mikrofon oder Speicher.

### Sicherungen und Bildschirmfotos

Die App schließt ihre Daten von Android-Sicherungen und der Übertragung auf neue Geräte aus. Bildschirmfotos der App sind gesperrt.

### Löschen

Unter „Mehr“ → „Alles von diesem Handy löschen“ entfernst du Zugangsdaten, zwischengespeicherte Kontodaten, deine Planung und die Schlüssel. Wenn du die App deinstallierst oder in Android ihre Daten löschst, ist alles weg, auch Sprache und Design. Beim Entwickler liegen keine Daten, die gelöscht werden müssten.

### Änderungen

Änderungen an dieser Erklärung stehen im [CHANGELOG](CHANGELOG.md) und in der Versionsgeschichte dieser Datei.

---

## English

**In short:** Kontolupe collects no data. There is no developer server, no account with us, no ads, no analytics and no trackers.

### Controller

Kontolupe is a free open-source project. The developer runs no service your data passes through and receives no data from the app. Contact: kontolupe@2csystems.de

### What data does the app process?

- **Banking data** (accounts, transactions, portfolio, Postbox documents): fetched directly from comdirect and stored encrypted on your device. Postbox documents stay only briefly in the app cache and are deleted when the app locks.
- **Credentials:** access number, PIN and the developer-access client ID and client secret are stored encrypted on the device; the key lives in the Android Keystore and is bound to your screen lock.
- **TAN:** you approve in the photoTAN app; the app never sees that TAN. Only if the bank sends a photoTAN image or SMS TAN instead of a push approval do you type the TAN into the app. It is sent directly to comdirect and not stored.
- **Session tokens** from comdirect are kept in memory only and expire at the latest when the app is closed.
- **Your planning** (category rules, budgets, savings goals, tax profile) is stored encrypted on the device; language and theme in private app preferences.

### Who receives data?

Only comdirect (`api.comdirect.de`, HTTPS only, system-trusted certificates only), to fetch your own data. The app cannot technically reach any other address. Nothing is sent to the developer or third parties. comdirect's own privacy policy applies to processing on their side.

Only when **you** share something (e.g. CSV/PDF export, tax package, Postbox document) does Android hand the file to the app you pick in the share sheet.

### No analytics, no ads

The app contains no ads, no analytics or crash-reporting services, no Google Play Services and no Firebase.

### Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | connection to the comdirect REST API |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | unlock with fingerprint/face or device PIN (from the AndroidX Biometric library) |
| `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | internal AndroidX protection permission, used only by the app itself |

No permissions for contacts, location, camera, microphone or storage.

### Backups and screenshots

The app excludes its data from Android backups and device-to-device transfer. Screenshots of the app are blocked.

### Deletion

Under "More" → "Delete everything from this phone" you remove credentials, cached banking data, your planning and the keys. Uninstalling the app or clearing its data in Android removes everything, including language and theme. The developer holds no data that would need deleting.

### Changes

Changes to this policy are noted in the [CHANGELOG](CHANGELOG.md) and in this file's version history.
