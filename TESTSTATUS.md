# Dear Year 0.2 – Prüfstatus

- [x] Java-17-Quellsyntax aller neun Klassen über JavacTask.parse.
- [x] Reine Java-Logiktests: Reiseerkennung, Trennung über Heimtag, Datumsspanne,
      Region nach Anzahl unterschiedlicher Fototage, Haversine-Distanz am Datumswechsel,
      zeitliche Vielfalt und Qualitätsrangfolge von Highlights, Randfälle der Zielzahl.
- [x] Schlüssel-Aufrufe auf temporärem PKCS12-Testschlüssel geprüft.
- [x] Ressourcen-XML und Manifest ohne INTERNET-Berechtigung geprüft.
- [x] SQL-Schemamigration mit vorhandener v1-Auswahl in SQLite geprüft.
- [ ] Vollständige Android-Kompilierung, APK-Signierung im GitHub-Runner und Gerätetest.
- [ ] Auf dem Handy tatsächlichen GPS-Metadatenzugriff, getrennte Buchentscheidungen,
      Backup-Restore sowie Galeriealbum-Update (inkl. unveränderter Originale) prüfen.
- [ ] Erstes Update von v0.1 via JSON-Backup auf den dauerhaft signierten Build testen.
- [ ] Hersteller-spezifische MediaStore-, Benachrichtigungs- und Pixum-Albumdarstellung testen.

Die Tests sind in tests/ enthalten. Der GitHub-Build führt die unabhängigen
Java-Logiktests automatisch aus, bevor er die APK erstellt.
