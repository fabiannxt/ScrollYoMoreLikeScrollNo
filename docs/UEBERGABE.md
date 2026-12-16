# Übergabe

**Stand:** 16.12.2026 · Version 0.1.0 (noch nicht veröffentlicht)
**Getestet:** Logik mit Unit-Tests. Auf einem echten Handy noch **nicht** getestet – die Erkennung
der Instagram-/YouTube-Bildschirme muss auf dem Gerät geprüft und ggf. per Diagnose angepasst werden.

## Installieren (einmalig)

1. **Obtainium** installieren: https://github.com/ImranR98/Obtainium/releases → neueste
   `app-arm64-v8a-release.apk` herunterladen und öffnen (Installation aus dieser Quelle erlauben).
2. In Obtainium **„App hinzufügen“** → Adresse eintragen:
   `https://github.com/fabiannxt/ScrollYoMoreLikeScrollNo` → **Hinzufügen** → **Installieren**.
3. ScrollNo öffnen → **„Bedienungshilfen öffnen“** → *Installierte Apps* → **ScrollNo – Blocker** → einschalten.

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
- **Release starten:** Satz „jetzt neues release“ – den Rest macht die Entwicklung.

## Konten / Freischaltungen

- GitHub-Repository: `fabiannxt/ScrollYoMoreLikeScrollNo` (öffentlich, GPLv3)
- Signaturschlüssel: als GitHub-Secrets hinterlegt (nie im Repository)
