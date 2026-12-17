# Übergabe

**Stand:** 17.12.2026 · Version 0.2.0 (neu: Instagram-Pausen, siehe CHANGELOG)
**Hinweis 0.2.0:** Die Instagram-Pausen sind mit Unit-Tests geprüft, auf dem Handy aber noch **nicht**
ausprobiert (Testschritte 9d–9h).

Vorher, Version 0.1.0 (erstes Release, 16.12.2026):
**Getestet:** Logik mit Unit-Tests (38). Auf dem Samsung S24 (Android 17, One UI 9) mit der Test-Version
von Hand ausprobiert: Instagram 459 (Reels-Knopf, Startseite, Nachrichten, Profil, „Gefolgt“,
geschickte Reels) und YouTube 21.49 (Shorts-Knopf, Shorts-Reihe). Die allerletzten Änderungen
(Überspringen der Reels beim Wischen ohne Vorhang, Einrichtungs-Liste) sind auf dem Handy **noch nicht**
geprüft. Die signierte Release-APK selbst ist noch nicht auf einem Gerät installiert worden.

## Installieren (einmalig)

1. **Obtainium** installieren: https://github.com/ImranR98/Obtainium/releases → neueste
   `app-arm64-v8a-release.apk` herunterladen und öffnen (Installation aus dieser Quelle erlauben).
2. In Obtainium **„App hinzufügen“** → Adresse eintragen:
   `https://github.com/fabiannxt/ScrollYoMoreLikeScrollNo` → **Hinzufügen** → **Installieren**.
3. ScrollNo öffnen → Reiter **Status**: Die Einrichtungs-Liste zeigt, was noch fehlt, und führt mit
   je einem Knopf hin (eingeschränkte Einstellungen, Blocker einschalten, Akku).
4. Läuft die Test-Version auch: „ScrollNo Test – Blocker“ in den Bedienungshilfen **ausschalten**.
   Regeln übernehmen: Test-App → Regeln → Sicherung → Als Datei speichern, dann in ScrollNo laden.

### Wenn der Schalter grau ist („Eingeschränkte Einstellung“)

Android schützt Bedienungshilfen bei Apps, die nicht aus dem Play Store kommen. So gibst du sie frei
(Samsung, One UI):

1. Einstellungen → **Apps** → **ScrollNo**
2. Oben rechts **⋮** → **„Eingeschränkte Einstellungen zulassen“** → bestätigen
3. Zurück zu Bedienungshilfen → ScrollNo einschalten

### Samsung: Akku

Damit Samsung den Blocker nicht schlafen legt: Einstellungen → Apps → ScrollNo → Akku →
**„Nicht eingeschränkt“**.

## Updates

Obtainium prüft GitHub und zeigt neue Versionen an → **Aktualisieren**. Einstellungen bleiben erhalten.

## Was man wissen muss

- **Kein Internet:** Die App hat keine Internet-Berechtigung. Das siehst du in den App-Infos unter
  Berechtigungen.
- **Ausschalten geht** über die Android-Einstellungen (Bedienungshilfen). Die App selbst erschwert
  nur das Ändern der Regeln (2 Minuten warten) – diese Sperre lässt sich in den Regeln ausschalten.
- **Nach Instagram-/YouTube-Updates** kann die Erkennung aussetzen. Dann im Reiter **Diagnose**
  den betroffenen Bildschirm erfassen und das Ergebnis schicken.
- **Release starten:** Satz „jetzt neues release“ – den Rest macht die Entwicklung; GitHub baut und
  veröffentlicht von selbst, sobald die neue Versionsnummer hochgeladen ist. Nach ca. 5 Minuten ist
  die neue Version unter *Releases* und in Obtainium. Notfalls von Hand: **Actions → „Release (Android)“
  → „Run workflow“**.

## Konten / Freischaltungen

- GitHub-Repository: `fabiannxt/ScrollYoMoreLikeScrollNo` (öffentlich, GPLv3)
- Signaturschlüssel: als GitHub-Secrets hinterlegt (nie im Repository)
