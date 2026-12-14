# Aufnahme bei F-Droid

Dieser Ordner enthält den Entwurf der Metadatei für das offizielle F-Droid-Verzeichnis
([fdroiddata](https://gitlab.com/fdroid/fdroiddata)). Beschreibungen, Icon, Screenshots und
Änderungshinweise liest F-Droid direkt aus `fastlane/metadata/android/<Sprache>/` in diesem Repo.

## Voraussetzungen

1. Release `v0.5.0` ist auf GitHub veröffentlicht (Workflow „Release“, APK `kontolupe-0.5.0.apk`).
2. Screenshots liegen in `fastlane/metadata/android/de-DE/images/phoneScreenshots/` und
   `.../en-US/images/phoneScreenshots/` (aus dem CI-Artefakt `store-screenshots`, Dateien `1_overview.png` … `6_postbox.png`; F-Droid sortiert nach Namen).
3. Ein GitLab-Konto: `kontolupe` (angelegt 2026-12-14), Fork `gitlab.com/kontolupe/fdroiddata` vorhanden.
4. **Mindestens 6 Monate öffentliche Pflege** (F-Droid-Aufnahmeregel). Repo öffentlich seit 2026-12-12 → Antrag frühestens ab Mitte Juni 2027.

## Schritt für Schritt

1. **Werte eintragen** in `fdroid/io.github.t0m5d1n3r.kontolupe.yml`:
   - `AllowedAPKSigningKeys`: SHA-256 des Release-Zertifikats, kleingeschrieben, ohne Doppelpunkte.
     Steht in den Release-Notizen auf GitHub („certificate SHA-256 digest“) oder:
     ```sh
     apksigner verify --print-certs kontolupe-0.5.0.apk | grep SHA-256
     ```
   - `commit:` den vollen Commit-Hash des Tags (F-Droid bevorzugt Hashes statt Tag-Namen):
     ```sh
     git rev-parse v0.5.0^{commit}
     ```
   - Die Kommentarzeilen oben entfernen.
2. **fdroiddata forken:** <https://gitlab.com/fdroid/fdroiddata> → „Fork“.
3. **Branch anlegen** im Fork, z. B. `io.github.t0m5d1n3r.kontolupe`.
4. **Datei hinzufügen** als `metadata/io.github.t0m5d1n3r.kontolupe.yml` (Inhalt aus diesem Ordner).
5. **Optional lokal prüfen** (Linux, mit [fdroidserver](https://f-droid.org/docs/Installing_the_Server_and_Repo_Tools/)):
   ```sh
   fdroid rewritemeta io.github.t0m5d1n3r.kontolupe   # bringt die Datei ins Normalformat
   fdroid lint io.github.t0m5d1n3r.kontolupe
   fdroid checkupdates --allow-dirty io.github.t0m5d1n3r.kontolupe
   fdroid build -v -l io.github.t0m5d1n3r.kontolupe
   ```
   Ohne lokale Prüfung läuft dieselbe Prüfung in der GitLab-CI des Merge Requests.
6. **Merge Request** gegen `fdroiddata:master` öffnen, Vorlage „App inclusion“ wählen und ausfüllen:
   - kurz, was die App macht; Link auf das GitHub-Repo
   - Hinweis auf die Anti-Feature **NonFreeNet** (App benötigt die comdirect REST API)
   - Hinweis auf reproduzierbaren Build (`Binaries` + `AllowedAPKSigningKeys`)
   - Kästchen zur KI-Nutzung wahrheitsgemäß ausfüllen, falls die Vorlage danach fragt
7. **CI des Merge Requests abwarten.** Schlägt `fdroid build` fehl, Log lesen; typische Ursachen:
   fehlende SDK-Plattform 37.2 auf dem Buildserver, JDK-Version, Unterschiede zum GitHub-APK
   (dann meldet der Build „APKs differ“ – Ursache mit `diffoscope` suchen).
8. Nach dem Merge dauert es meist einige Tage, bis die App im F-Droid-Verzeichnis erscheint.

Hinweis: Die Kategorien stehen in `config/categories.yml` von fdroiddata (z. B. „Finance Manager“;
die alte Kategorie „Money“ gibt es nicht mehr).

## Spätere Versionen

`AutoUpdateMode: Version` und `UpdateCheckMode: Tags`: F-Droid erkennt neue Tags `v*` selbst
und legt den Build-Eintrag an. Dafür muss in jedem Tag `versionCode`/`versionName` in
`app/build.gradle.kts` stimmen und ein `fastlane/.../changelogs/<versionCode>.txt` existieren
(höchstens 500 Zeichen).

## Warum reproduzierbar?

F-Droid baut die App aus dem Quelltext nach. Stimmt das Ergebnis Byte für Byte mit dem
signierten GitHub-APK überein, veröffentlicht F-Droid das APK mit **unserer** Signatur. Dann
lassen sich GitHub- und F-Droid-Versionen gegenseitig aktualisieren. Dafür sorgen im Build:
keine Git-Infos (`vcsInfo.include = false`), kein Abhängigkeits-Block (`dependenciesInfo`),
feste Zeitstempel (Standard bei AGP), keine PNG-Ressourcen, LF-Zeilenenden (`.gitattributes`).
