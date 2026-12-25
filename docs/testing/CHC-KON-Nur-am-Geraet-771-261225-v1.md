# Build 771: Was nur ein echtes Gerät zeigen kann

Entwurf. Die automatischen Tests laufen auf einem nachgebildeten Android bis Version 14, ohne Kamera, ohne echte Zusatz-Apps
nebeneinander und ohne Hersteller-Besonderheiten. Diese Punkte bleiben deshalb für Telefon und Tablet. Nur TEST-Daten.
Reihenfolge: oben steht, was am meisten Schaden machen könnte.

| Nr. | Was | Warum nur am Gerät | Testfall |
|---|---|---|---|
| 1 | Update von Build 770 auf 771 über die installierten Apps, mit Daten; erst Kontor, dann die Zusatz-Apps | Signatur, Reihenfolge und echte Datenbank des Geräts | vorher Datensicherung |
| 2 | Kontor 771 mit einer noch alten Zusatz-App, und umgekehrt | zwei echte Apps, die miteinander sprechen | – |
| 3 | Beim Speichern drehen oder die App verlassen | echte Geschwindigkeit; Android beendet Apps auch selbst | TF 211 bis 214 |
| 4 | Dasselbe mit „Aktivitäten nicht aufbewahren“ (Entwickleroptionen) | strengste Probe, ob Eingaben bleiben; danach wieder ausschalten | TF 185 bis 188 |
| 5 | Datei der eigenen Bank einlesen, auch über „Teilen“ aus der Bank-App | echte Dateien unterscheiden sich; bitte keine echten Daten weitergeben | TF 204 bis 206 |
| 6 | Foto eines Belegs mit der Kamera, sofort „Zurück“ | echte Kamera, große Bilder | TF 214 |
| 7 | Erinnerung nach Neustart, im Energiesparmodus und über Nacht | jeder Hersteller spart anders Strom | TF 193 |
| 8 | Termin im Handy-Kalender: genau einmal, auch nach dem Update | echter Kalender mit Konto | TF 212 |
| 9 | Uhrzeit, Akku und die drei Knöpfe unten: Android 15 oder neuer, einmal mit Gesten, einmal mit Knöpfen | die Tests enden bei Android 14 | TF 215 |
| 10 | Liste vom Papier scannen: gerader Ausdruck, schräges Foto, schlechtes Licht | echte Texterkennung | TF 210 |
| 11 | Große Datei aus einer Cloud wählen | die Cloud nennt die Größe manchmal nicht | TF 195, 196 |
| 12 | Größte Schrift **und** größte Anzeige zusammen | Hersteller erlauben verschieden viel | TF 189, 198 bis 203 |
| 13 | TalkBack: Kunde anlegen, Rechnung abschließen, Zahlung entfernen und „Rückgängig“ | die Tests prüfen Namen, nicht was vorgelesen wird | – |
| 14 | Älteres Telefon mit vielen Einträgen: starten, blättern, suchen | echte Geschwindigkeit | TF 190 |

Bitte bei jeder Auffälligkeit notieren: Gerät, Android-Version, App und Build, was Sie getippt haben, was zu sehen war.
