# Dear Year · Android 0.1.0

Eine lokale Jahresfotobuch-App im Editorial-Design. Android 10 und neuer (API 29+).
Java 17, native Android-Views, keine Laufzeitbibliotheken von Drittanbietern.

## App installieren (Windows oder macOS)

Dieses Paket enthält den **Quellcode**, keine fertig kompilierte APK. Ein vollständiger
Android-Build und ein Test auf einem echten Gerät waren in der Erstellungsumgebung
nicht möglich. Java-Quellsyntax und Ressourcen-XML wurden geprüft.

1. Installiere Android Studio von https://developer.android.com/studio.
2. Installiere im SDK Manager die Plattform Android 15 (API 35) und die Build-Tools 35.0.0.
3. Entpacke die Projekt-ZIP und öffne den Ordner `DearYear` in Android Studio.
4. Verwende JDK 17 (oder ein kompatibles Android-Studio-JDK) und Gradle **8.9**.
   Das Projekt verwendet Android Gradle Plugin 8.7.3. Weil kein Gradle-Wrapper erzeugt
   werden konnte, installiere Gradle 8.9 lokal und stelle unter
   Settings > Build, Execution, Deployment > Build Tools > Gradle als Distribution
   die lokale Gradle-Installation ein. Alternativ im Projektordner:
   `gradle wrapper --gradle-version 8.9`, dann Android Studio erneut öffnen.
5. Warte den Gradle-Sync ab. Über **Build > Build App Bundle(s) / APK(s) > Build APK(s)**
   bzw. im Terminal mit `gradle :app:assembleDebug` wird die Test-APK erstellt.
6. Sie liegt unter `app/build/outputs/apk/debug/app-debug.apk`. Kopiere die Datei
   per USB auf das Handy und installiere sie. Android fragt ggf. nach der Erlaubnis,
   Apps aus dieser Quelle zu installieren. Aktiviere sie nur für diese Installation.
   Alternativ kann Android Studio die Test-App direkt per USB-Debugging installieren.

### Windows: vereinfachter Build

Nach Installation von Android Studio, API 35 und Build-Tools 35.0.0 kannst du
statt der manuellen Gradle-Einrichtung die beigelegte Datei
`APK-erstellen.ps1` in PowerShell im Projektordner ausführen:
` .\APK-erstellen.ps1 ` (ohne Leerzeichen am Rand). Sie lädt bei Bedarf
Gradle 8.9 von der offiziellen Website und prüft dessen veröffentlichte SHA-256-Summe.
Anschließend erstellt sie `DearYear.apk` im Projektordner. Das Skript ist eine
ungetestete Build-Hilfe, es greift nicht auf deine Bilder zu. Falls die
PowerShell-Richtlinie das Skript blockiert, nutze den oben beschriebenen
Android-Studio-Weg.

**Nur der Build** braucht ggf. eine Internetverbindung für SDK- und Gradle-Downloads.
Die fertig installierte Dear-Year-App hat keine INTERNET-Berechtigung.

Optional liegt ein manuell auslösbarer GitHub-Actions-Workflow bei. Er baut aus dem
Quellcode eine Debug-APK, falls du den Code selbst in ein passendes Repository lädst.
Er ist nicht ausgeführt oder bereitgestellt worden. Für reinen Offline-Betrieb
der App ist er nicht nötig. Lade keine persönlichen Fotos in ein Repository.

## Erste Schritte

1. Fotos freigeben. Auf Android 14+ können auch nur ausgewählte Bilder erlaubt werden.
2. Gewünschte Ordner auswählen (Kameraordner als Vorschlag, sonst selbst auswählen).
   Schulbilder und andere private Ordner bewusst abwählen. Exportordner werden
   nicht erneut als Quelle aufgenommen.
3. In der Jahresbibliothek ein Jahr wählen, dann einen Monat oder alle Monate.
4. Links = nicht fürs Buch, rechts = behalten, oben = Lieblingsfoto.
   Die Tasten sind eine Alternative zu Gesten. „Später“ lässt das Foto offen.
   Nichts wird aus der Galerie gelöscht. Zurück nimmt eine Entscheidung der
   laufenden Sitzung zurück. Die Rundengröße (10/25/50/100 Fotos) ist einstellbar.
5. Schnellrunde: Vergleicht maximal 250 offene Fotos anhand einer lokalen
   Bildähnlichkeits-Heuristik (64-bit dHash, enger Zeitabstand), empfiehlt in
   ähnlichen Gruppen ein Foto anhand einfacher Qualitätswerte. Keine echte
   semantische KI: die Vorschläge können Fehler enthalten. Andere Gruppenbilder
   bleiben offen und können jederzeit manuell ausgewählt werden.
6. Unter Fotobuch: chronologische Monatsvorschau, Lieblingsbilder groß dargestellt.
   Antippen zum Korrigieren. Exportiert Originalkopien in einen neuen Ordner
   Pictures/Dear Year JAHR – ZEITSTEMPEL. Bei Pixum manuell auswählen.
   Keine direkte Pixum-API oder fertige Druckdatei, die Übergabe muss am Gerät
   getestet werden. Mehrfacher Export legt bewusst einen neuen Ordner an.
7. Einstellungen: optionaler Monatsrückblick (am letzten Tag zur gewählten Uhrzeit,
   unter Android ggf. verspätet; Berechtigung erforderlich).
8. Einstellungen > Auswahl sichern: erstellt eine lokale JSON-Datei unter
   Download/Dear Year. Enthält Auswahlentscheidungen und Datumskorrekturen,
   keine Fotos. Originale zusätzlich separat sichern. Beim Wiederherstellen
   werden Fotos anhand der vorhandenen ID und Metadaten oder einer eindeutigen
   Metadaten-Signatur zugeordnet; geänderte Dateinamen oder Zeitstempel können
   eine Zuordnung verhindern. Kein Passwortschutz dieser v0.1-Sicherung.

## Datenschutz

- Keine INTERNET-Berechtigung, keine Werbung, kein Konto, keine externen Modelldienste.
- Keine automatische Cloud-Sicherung der App; Android-Datenextraktionsregeln
  schließen die Datenverzeichnisse aus.
- Dear Year liest Bilder und legt bei aktivem Export nur eigene Kopien an.
  Keine Änderung oder Löschung von Quellbildern. Datumskorrektur wird nur in der App gespeichert.
- Bei der ersten Freigabe erfasst die App Metadaten der freigegebenen Galerie,
  der eigentliche Foto- und Bildanalysebereich bleibt auf gewählte Ordner beschränkt.
- Fotos, die ausschließlich in einer Online-Cloud verfügbar sind, werden nicht
  automatisch heruntergeladen. Importiere sie vorher lokal, wenn du das möchtest.
- Andere Apps (z.B. Google Fotos) können unabhängig von Dear Year Bilder aus
  der Galerie oder exportierte Ordner sichern. Deren Synchronisation prüfen.
- Der Dateiimport für die Wiederherstellung verwendet Androids Dateiauswahl.
  Wähle dort den internen Speicher, nicht einen Cloud-Anbieter.

## Akzeptanztests vor dem Alltagseinsatz

- Android 10, 13 und 14/15: Zugriff erlaubt, verweigert, teilweise gewährt.
- Neue Fotos hinzufügen, App erneut öffnen; Ordnerwahl und bisherige Entscheidungen prüfen.
- Porträt- und Querformat, Gesten, Zurück, „Später“, alte Jahre, Datumskorrektur.
- Ähnliche Bilder vergleichen; prüfen, dass Gruppenmitglieder nicht automatisch abgelehnt sind.
- App beenden und wieder öffnen; Auswahl muss gespeichert bleiben.
- Export aus einem Testjahr mit wenigen Bildern, anschließend Originaldateien und Kopien
  vergleichen; Pixum-Import am Handy ausprobieren.
- Sicherung erstellen, Auswahl ändern, Sicherung wiederherstellen.
- Flugmodus: alle grundlegenden App-Funktionen außer optionaler Bestellung
  beim Fotobuchanbieter müssen funktionieren.
- Monatsende: Benachrichtigung zulassen, deaktivieren, Uhr ändern; nach Neustart prüfen.
- Prüfen, ob beim Export lokale Galerie-/Cloud-Synchronisation unabhängig von der App aktiv ist.

## Noch nicht enthalten

Eine tatsächlich kompilierte APK, Gerätetest, Passwortverschlüsselung oder
Vollsicherung der Originalbilder, automatisches Layout bei Pixum, semantische KI,
gemeinsame Bücher über mehrere Geräte. In der ersten Version ist die Fotobuchansicht
eine lokale Auswahlvorschau, keine verbindliche Druckvorschau.
