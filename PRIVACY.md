# Datenschutzerklärung (Entwurf)

> Entwurf, Stand Etappe 1. Vor der ersten Veröffentlichung wird er vollständig überarbeitet und geprüft.

**Kurz:** Kontolupe sammelt keine Daten. Es gibt keinen Server des Entwicklers, kein Konto bei uns, keine Werbung und kein Tracking.

## Welche Daten verarbeitet die App?

- **Bankdaten** (Konten, Umsätze, Depot): Die App ruft sie direkt bei der comdirect ab und speichert sie verschlüsselt auf deinem Gerät.
- **Zugangsdaten:** Zugangsnummer, PIN und die API-Zugangsdaten werden nur verschlüsselt im geschützten Speicher deines Geräts abgelegt (Android Keystore). Die Freigabe erteilst du in der photoTAN-App; die App sieht dabei keine TAN. Nur falls die Bank statt der Push-Freigabe eine photoTAN-Grafik oder SMS-TAN schickt, tippst du die TAN in der App ein. Sie wird direkt an die comdirect gesendet und nicht gespeichert.
- **Anmelde-Tokens** der comdirect liegen nur im Arbeitsspeicher und verfallen spätestens beim Schließen der App.

## An wen werden Daten übermittelt?

Ausschließlich an die comdirect (`api.comdirect.de`, nur verschlüsselt per HTTPS), um deine eigenen Daten abzurufen. Andere Adressen kann die App technisch nicht erreichen. Es gibt keine Übermittlung an den Entwickler oder an Dritte.

## Sicherungen

Die App schließt ihre Daten von Android-Sicherungen und der Übertragung auf neue Geräte aus. Bildschirmfotos der App sind gesperrt.

## Löschen

Unter „Mehr“ → „Alles von diesem Handy löschen“ entfernst du Zugangsdaten, zwischengespeicherte Kontodaten und Schlüssel. Auch wenn du die App deinstallierst oder in Android ihre Daten löschst, sind alle gespeicherten Daten weg.

## Kontakt

Fragen und Hinweise bitte als Issue im GitHub-Projekt.
