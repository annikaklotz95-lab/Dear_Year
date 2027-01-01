# Dear Year 0.2 — Update auf dem Handy

## 0. Deine bisherigen Entscheidungen sichern (sehr wichtig)

Öffne die noch installierte App v0.1 und gehe in Einstellungen > Auswahl sichern (JSON).
Prüfe in Eigene Dateien > Interner Speicher > Download > Dear Year, dass die JSON-Datei
vorhanden und nicht leer ist. Bewahre sicherheitshalber eine zweite lokale Kopie auf dem PC
oder USB-Stick auf. **Die alte App jetzt noch nicht deinstallieren.** Originalfotos bleiben
in deiner normalen Galerie; die JSON-Datei enthält nur Entscheidungen.

Die alte APK wurde mit einem temporären Debug-Schlüssel signiert. Der neue dauerhafte
Schlüssel ermöglicht anschließend Updates ohne erneute Deinstallation, passt aber nicht
zu v0.1. Die Sicherung ist deshalb für den einmaligen Wechsel notwendig.

## 1. Dateien im bestehenden privaten GitHub-Repository aktualisieren

Entpacke die ZIP-Datei. Gehe in dein bestehendes Repository **Dear_Year** > Code.
Lade den Inhalt des Ordners DearYear-v02 in die Wurzel des Repositorys hoch, nicht den
umgebenden Ordner. Bestehende Dateien werden aktualisiert. Wenn du zwischenzeitlich
selbst App-Code geändert hast, vergleiche ihn vor dem Überschreiben.

Wichtig sind insbesondere app/, tests/, build.gradle, settings.gradle, gradle.properties.
Im Ordner .github/workflows müssen **android.yml** (ersetzt den bisherigen Workflow) und
**signing-key.yml** (neu) liegen. Da GitHub beim vorigen Upload den versteckten Ordner nicht
übernommen hat, öffne/erstelle die beiden Workflow-Dateien gegebenenfalls direkt über
Code > Add file > Create new file und kopiere jeweils den Dateiinhalt aus dem Paket.
Dateiname für die neue Datei: .github/workflows/signing-key.yml.
Committe beide Dateien auf den Standardbranch (main). Falls Copilot einen Pull Request
erstellt, erst prüfen und mergen.

## 2. Dauerhaften Schlüssel EINMAL einrichten

Diese Schritte sind nur einmal nötig. Der Schlüssel dient der APK-Signatur, nicht der
Verschlüsselung deiner Fotos. **Keine Fotos, Sicherungsdateien, Schlüssel oder Passwörter
in die Repository-Dateien schreiben oder im Chat teilen.** Das Repository privat lassen.

1. Repository > Settings > Secrets and variables > Actions > New repository secret.
2. Name: DEARYEAR_SIGNING_PASSWORD. Value: ein von dir gewähltes langes, zufälliges
   Passwort (mindestens 12, besser 20+ Zeichen). Bewahre das Passwort sicher bei dir auf.
3. Actions > Dear Year – Signaturschlüssel EINMAL erstellen > Run workflow > main.
4. Bei grünem Haken den abgeschlossenen Run öffnen. Unter Artifacts
   DearYear-Schluessel-NICHT-TEILEN herunterladen. ZIP entpacken; der Inhalt ist
   dearyear-signing-key.txt (ein verschlüsselter PKCS12-Keystore, Base64-kodiert).
   Diese Datei und das Passwort **sicher und getrennt** lokal aufbewahren. 
5. Öffne die Textdatei in Editor, Strg+A, Strg+C. Wieder Settings > Secrets and variables
   > Actions > New repository secret.
6. Name: DEARYEAR_KEYSTORE_B64. Value: den vollständigen Inhalt der Textdatei einfügen.
7. Secret speichern. Der Schlüssel-Workflow wird für spätere App-Versionen **nicht**
   erneut gestartet. Falls der Schlüssel verloren geht, kann man keine Updates über
   die installierte Version installieren.

Die Schlüsseldatei wird nur als kurzzeitig verfügbares, passwortgeschütztes Artefakt
bereitgestellt; die GitHub Actions Secrets werden beim Build verwendet. Der Schlüssel
wird niemals in die Repository-Dateien geschrieben.

## 3. APK erstellen

Actions > Dear Year – Test-APK > Run workflow > main. Nach erfolgreichem Build
DearYear-Test-APK unter Artifacts herunterladen und entpacken. Darin ist app-debug.apk.
Der Workflow prüft zusätzlich die APK-Signatur, die Reise-/Highlight-Algorithmen und
dass die fertige APK keine INTERNET-Berechtigung enthält.

Wenn ein Fehler erscheint: Den fehlgeschlagenen Schritt öffnen und Fehlertext schicken.
Nicht erneut den Signaturschlüssel erzeugen.

## 4. Einmaliger Wechsel von 0.1 auf 0.2

Erst wenn die **neue APK heruntergeladen** und die alte Auswahl-Sicherung sicher vorhanden
ist: die alte Dear-Year-App deinstallieren (die lokalen Originalfotos bleiben in der Galerie).
Danach die neue APK installieren. App öffnen, dieselben Fotoordner auswählen und über
Einstellungen > Auswahl wiederherstellen die alte JSON-Datei aus dem lokalen Speicher wählen.
Prüfe einige bekannte Entscheidungen. Monatsbenachrichtigung ggf. wieder aktivieren.

Spätere Versionen mit demselben Paketnamen und demselben Signaturschlüssel können als
normales Update installiert werden. Eine Sicherung vor einem Update bleibt empfehlenswert.

## 5. Neue Funktionen ausprobieren

- **Reisen:** Reise manuell nach Zeitraum anlegen oder GPS-Aufnahmeorte lesen.
  Wähle die Alltagsregion anhand von Beispielfoto, Fototagen und ungefährer Koordinate.
  Dear Year schlägt dann Zeiträume mit weiter entfernten Aufnahmeorten vor. Du bestätigst
  und benennst sie. Die Reiseauswahl ist unabhängig vom Jahresbuch.
- **Bücher:** Monatskapitel im Jahresbuch, Tageskapitel im Reisebuch. Die schematische
  Fotostandort-Linie verbindet vorhandene GPS-Punkte; sie ist keine Straßenkarte.
- **Vorauswahl:** Highlights (30/60/120, zeitlich ausgewogen) oder Serienvergleich.
  Nicht vorgeschlagene Bilder bleiben offen. Bei sehr großen Fotomengen wird nur
  eine begrenzte Stichprobe verglichen. Die Analyse ist eine einfache lokale Heuristik,
  kein semantisches KI-Modell. 
- **Galeriealbum aktualisieren:** Beim ersten Export entsteht z.B. Pictures/Dear Year 2026.
  Beim nächsten Export werden neue Kopien ergänzt, vorhandene erkannt. Wenn ein zuvor
  exportiertes, noch sichtbares Foto aus der Auswahl genommen wurde, wird nur seine
  eindeutig app-eigene Kopie entfernt. Unklare Kopien, alte v0.1-Exportordner und
  alle Originalfotos bleiben erhalten. Bei einem Fehler beim Kopieren bleiben alte
  Exportkopien unverändert. Hersteller können die Freigabe und Sichtbarkeit von Alben
  unterschiedlich behandeln; bitte auf deinem Handy testen.

## Datenschutz und Grenzen

Keine Internetberechtigung der App, keine Live-Ortung, kein Online-Geocoder.
Die Standortberechtigung dient ausschließlich dazu, vorhandene GPS-Metadaten der
freigegebenen lokalen Fotos zu lesen. Die gelesenen Koordinaten bleiben in der laufenden
App-Sitzung; gespeicherte Reisebücher enthalten Titel und Zeiträume. Ohne vollständige
GPS-Daten bleiben Vorschläge unvollständig; Ortsnamen werden noch manuell eingegeben.
Fotos werden nicht automatisch abgelehnt oder aus der Quelle gelöscht.
Andere Apps, z.B. eine Galerie-Cloud-Sicherung oder Pixum, können mit ihren eigenen
Berechtigungen hochladen; Dear Year selbst überträgt nichts.

Die App wurde im vorliegenden Paket nicht als APK kompiliert oder auf Android ausgeführt.
Die v0.2-Quellsyntax, Migration-SQL, zwei unabhängige lokale Algorithmen und die
Schlüssel-Werkzeugaufrufe wurden geprüft. Den echten Build erledigt dein GitHub-Workflow.
