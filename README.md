# Dear Year 0.2.0

Native lokale Android-App im Editorial-Design, ab Android 10. Java 17, Android SDK 35,
Gradle 8.9, Android Gradle Plugin 8.7.3. Kein INTERNET-Zugriff, kein Konto, keine Werbung.
Keine Drittanbieter-Laufzeitbibliotheken.

**Zum Update vom bereits installierten Dear Year 0.1 siehe UPDATE-ANLEITUNG.md.**

## Neu in 0.2

- Reisebibliothek: lokale GPS-basierte Vorschläge anhand einer bestätigten Alltagsregion;
  alternativ manuell Reisezeitraum und Titel vergeben.
- Getrennte, dauerhaft gespeicherte Reisebuch-Auswahl; Jahresbuchentscheidungen bleiben.
- Reise-Tageskapitel, schematischer Verlauf der vorhandenen Aufnahmeorte.
- Highlights mit 30/60/120 Vorschlägen (zeitliche Vielfalt plus einfache Qualitätswerte).
- Serienvergleich und vollständiger manueller Modus bleiben verfügbar.
- Dauerhafte, je Buch benannte lokale Galeriealben; aktualisieren statt Zeitstempelordner.
  Entfernt nur eindeutig zugeordnete eigene Exportkopien, niemals Quellfotos.
- Datenbankmigration ohne Löschen alter Entscheidungen; Backup-Format v2 inklusive
  Reisebüchern, v1-Backups weiterhin lesbar.
- GitHub Actions mit dauerhaftem, benutzereigenem Signaturschlüssel.

## Build

Das bestehende GitHub-Repository enthält die Workflows unter .github/workflows.
Die Anleitung zur einmaligen Schlüsselgenerierung und Installation liegt im Paket.
Für einen lokalen Test-Build ist Android Studio mit API 35, Build-Tools 35.0.0 und
Gradle 8.9 nötig. Optional: DEARYEAR_KEYSTORE_FILE und DEARYEAR_SIGNING_PASSWORD als
Umgebungsvariablen setzen, um denselben PKCS12-Schlüssel (Alias dearyear) zu verwenden.
Ohne sie entsteht lokal ein normales Debug-APK mit einem anderen Schlüssel.
Den lokalen Buildhelfer nur für lokale, nicht mit der GitHub-Version kompatible Tests
verwenden, falls kein eigener Schlüssel eingerichtet ist.

## Prüfstatus

Siehe TESTSTATUS.md. Die Java-Syntax und der Schlüssel-Workflow wurden statisch geprüft;
der tatsächliche Android-Build und Gerätetest stehen noch aus. Die Reiseerkennung ist
heuristisch, keine automatische Ortsnamenermittlung. Die Fotobuchansicht ist eine
Auswahlvorschau, keine fertige Pixum-Druckdatei.
