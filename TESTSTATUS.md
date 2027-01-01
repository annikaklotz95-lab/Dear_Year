# Prüfstatus v0.1.0

- Java 17 Quellsyntax (JavacTask.parse): fünf Klassen ohne Syntaxfehler.
- Android Manifest und alle Ressourcen-XML: XML-Parsing erfolgreich.
- Manifest enthält keine INTERNET-Berechtigung; allowBackup=false.
- Eine Android-Kompilierung, Signierung, Installation oder Ausführung war
  nicht möglich, da Android-SDK und Gradle in der Umgebung fehlen.
- Der optionale Windows-Buildhelfer und GitHub-Workflow wurden nicht ausgeführt.
- Separate Offline-HTML-Testversion: JavaScript-Syntax geprüft; Logiktest mit
  synthetischen Testdateien (Import, Duplikate, Jahresgruppen, Auswahl, Favorit,
  Rückgängig, ZIP-Export). Archiv wurde entpackt; CRC und Originalbytes stimmten.
  Dieser Test nutzte einen simulierten DOM, keinen echten Browser. Ein
  Browser-/Smartphone-Bedienungstest ist noch offen.
