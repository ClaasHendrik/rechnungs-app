# Was ist neu – Kontor Build 771

Für Testerinnen und Tester. Hier steht, was Sie in der App bemerken. Die Testfälle (TF) im Testprotokoll zeigen, wie Sie
es prüfen. Auch als Vorlage für die „Neuigkeiten“ im Play Store gedacht. Ältere Builds: Versionshinweise v5.

**Zusammen gehören:** Kontor 0.9.55 (Build 771) und die am selben Tag übergebenen Zusatz-Apps. Bitte alle Apps darüber
installieren, nicht vorher deinstallieren.

## Bitte nach dem Aktualisieren einmal ansehen

- **Aufgeteilte Belege:** In älteren Versionen konnte ein Beleg mit zwei Steuersätzen seine Aufteilung verlieren, wenn Sie ihn in
  „Belege & Ausgaben“ geöffnet und gespeichert haben, während Kontor gerade nicht antwortete. Das war selten. Sehen Sie bitte bei Belegen
  nach, die Sie aufgeteilt und später noch einmal geändert haben: Stehen beide Steuersätze noch da? Wenn nicht, teilen Sie den Beleg neu auf.

## Kontoauszug

- Kontor schlägt bei den Dateien der üblichen Banken gleich die richtigen Spalten vor, zum Beispiel bei Sparkasse,
  Volksbank, Commerzbank, Postbank und HypoVereinsbank. Die eigene Bank steht nicht mehr als Zahler da (TF 204, 205).
- Passt eine Auswahl nicht, sagt Kontor das und fragt noch einmal. Eine falsche Auswahl von früher wird berichtigt oder neu
  erfragt; was schon gespeichert ist, kommt nicht doppelt (TF 206).
- Das Fenster für die Spalten bleibt auf dem Telefon bedienbar (TF 182).
- Eine mit „Trotzdem hinzufügen“ ergänzte Zahlung können Sie wieder entfernen, auch mit „Rückgängig“ (TF 207).
- Zahlungen, die Ihre Bank erst vorgemerkt hat, liest Kontor noch nicht ein und sagt Ihnen, wie viele es sind. Sie kommen mit dem
  nächsten Auszug.

## Nichts doppelt, nichts halb

- Neue Termine, Lieferanten, Artikel, Bezugsquellen, Bestellungen und Stunden werden genau einmal gespeichert, auch wenn Sie
  das Gerät beim Speichern drehen oder die Seite verlassen (TF 211, 212, 213).
- Rechnungen, Aufträge, Zahlungen und Mahnungen entstehen auch bei zweimal schnellem Tippen nur einmal. Eine zweite gleiche Zahlung, die
  Sie wirklich wollen, geht weiterhin.
- Haben Sie eine Rechnung inzwischen auf einer anderen Seite abgeschlossen, öffnet Kontor sie so, wie sie abgeschlossen wurde. Vorher
  konnte sich die App dabei schließen.
- Ein aufgeteilter Beleg (zum Beispiel 19 % und 7 %) behält seine Aufteilung, auch wenn Kontor beim Öffnen gerade nicht antwortet.
- Teilen Sie einen Zeiteintrag zwischen Auftrag und Projekt auf, geht keine Stunde verloren.
- Ein Beleg und sein Foto gehören zusammen: Es gibt keinen Beleg ohne sein Foto mehr, weil die Seite zu früh geschlossen
  wurde (TF 214).
- Eine neue Datensicherung bleibt immer erhalten, auch wenn die Uhr des Telefons zurückgestellt wurde oder in der Nacht der
  Zeitumstellung. Vorher konnte sie in seltenen Fällen gleich wieder gelöscht werden.
- Preistabellen, Übungsdaten und alte Rechnungen werden ganz gespeichert oder gar nicht. Kann eine Datei nicht gespeichert
  werden, bleibt kein halber Eintrag zurück (TF 197).
- Alte Rechnungen ohne Nummer erkennt Kontor jetzt wieder, wenn Sie dieselbe Liste noch einmal wählen (TF 208). Klappt das
  Übernehmen nur zum Teil, sagt Kontor, wie viele fehlen, und holt genau diese nach.

## Klare Antworten

- Antwortet Kontor einer Zusatz-App nicht, sagen „Einkauf & Lager“, „Termine“, „Belege & Ausgaben“ und „Zeiten & Projekte“
  das ruhig auf der Seite, mit „Noch einmal versuchen“. Eine Liste sieht dann nicht mehr leer aus.
- Fehlermeldungen sind an vielen Stellen verständliche deutsche Sätze.
- Zu große Dateien nennt Kontor sofort beim Auswählen (TF 195, 196).
- Ein unmöglicher Preis in der Preistabelle wird gemeldet, der alte Preis bleibt (TF 192).
- Eine neue Preistabelle oder ein Branchenpaket mit Preistabelle blockiert Kontor nicht mehr, wenn im selben Augenblick Auswahlwerte
  dazukommen.
- Ein Rechnungsentwurf zeigt überall denselben Betrag, auch wenn Sie die Steuereinstellung ändern. Ein abgeschlossenes
  Angebot zeigt den Betrag, mit dem es abgeschlossen wurde.

## Kunden, Termine, Scanner

- Beim Kunden sehen Sie seine Angebote und Aufträge (TF 209).
- „Termine“ erinnert weiter, auch wenn Kontor gerade nicht läuft (TF 193). Im Handy-Kalender ändert sich nur etwas, wenn
  Kontor klar geantwortet hat. Nimmt der Kalender einen Eintrag nicht an, versucht „Termine“ es später noch einmal.
- „Scanner“ übernimmt aus Listen auch kurze Zeilen. Zeilen, die nicht sicher zu lesen sind, werden genannt statt falsch
  übernommen (TF 210).

## Bedienung

- Uhrzeit, Akku und die Knöpfe am unteren Rand sind in allen sechs Apps gut zu lesen, auch wenn Sie in Kontor „Immer hell“ oder
  „Immer dunkel“ gewählt haben. Im dunklen Aussehen gibt es keine hellen Flächen mehr (TF 215).
- Große Schrift: Die beiden Antworten einer Rückfrage liegen nie übereinander, Datumsfelder, Preise und lange Namen bleiben
  lesbar (TF 189, 198 bis 203).
- Passen zwei Knöpfe bei großer Schrift nicht nebeneinander, stehen sie untereinander, statt ihre Wörter zu zerteilen (TF 189). Fenster
  mit viel Text lassen sich scrollen, zum Beispiel „Rechnung abschließen?“ und „Alle Preise ändern“. Auf der Seite „Kontakte“
  ist „vCard-Datei auswählen …“ auch bei großer Schrift erreichbar.

## Bekannte Einschränkungen

- Zahlungen, die schon mit dem Namen der eigenen Bank als Zahler gespeichert sind, behalten diesen Namen. Zuordnen lassen sie
  sich über Rechnungsnummer und Betrag.
- Der Scanner nennt eine Zeile mit einer Straße ohne Hausnummer nur, er übernimmt sie nicht.
- Ändern Sie nach dem Tippen auf „Speichern“ noch einen Text, gilt der Stand vom Tippen.
- Kommen Sie erst nach mehr als sechs Tagen zu einem Formular zurück, das beim Speichern unterbrochen wurde, sehen Sie bitte zuerst
  nach, ob der Eintrag schon da ist.
- Rückzahlungen von Lieferanten, Gutschriften und fremde Währungen werden nicht zugeordnet.
- Mit einer alten Version von „Zeiten & Projekte“ können Stunden doppelt abgerechnet werden, solange deren Daten noch
  nicht an Kontor zurückgegeben sind.
- Bitte alle Apps aktualisieren: Eine ältere App „Belege & Ausgaben“ kann Zahlungen, die das neue Kontor schon eingelesen hat, ein
  zweites Mal hinzufügen.
- Bitte bleiben Sie je Konto bei einer Dateiart. Lesen Sie dieselben Tage einmal als CSV-Datei und einmal als CAMT-Datei ein, können
  Zahlungen zweimal in der Liste stehen, weil die Bank sie in beiden Dateien etwas anders beschreibt. Gebucht wird nichts von allein; mit
  „Ignorieren“ nehmen Sie die doppelte aus der Liste.
- Wurde eine Zahlung früher mit einem falschen Betrag eingelesen (zum Beispiel in Dollar statt in Euro), kommt die richtige neu dazu und
  die falsche bleibt stehen. Mit „Ignorieren“ nehmen Sie die falsche aus der Liste.
- Sehr große verschlüsselte Datensicherungen (über 16 MB) kann eine ältere Kontor-Version und das PC-Programm noch nicht
  öffnen.
- Meldet „Zeiten & Projekte“, dass etwas nicht geklappt hat, sehen Sie bitte zuerst in der Liste nach, bevor Sie die Stunden ändern und neu
  speichern. Manchmal ist der Eintrag schon da und stünde dann zweimal in der Liste.
- Drehen Sie das Gerät genau in dem Augenblick, in dem gespeichert wird, bietet die App in seltenen Fällen Eingaben an, die schon gespeichert
  sind. Sehen Sie dann bitte in der Liste nach und wählen Sie „Neu beginnen“.
- Wird die Seite einer Rechnung genau in dem Augenblick neu aufgebaut, in dem eine Mahnung entsteht, und Sie tippen noch einmal, können zwei
  Mahnstufen entstehen. Beide sehen Sie bei der Rechnung.
- Liegen alte Stunden oder Belege aus der Zeit vor Kontor auf zwei Telefonen, geben Sie sie bitte nur von einem Telefon an Kontor zurück.
  Sonst können sie in Kontor doppelt stehen.
- Eine interne Notiz bleibt nur erhalten, wenn Sie „Notiz speichern“ antippen, bevor Sie die Seite verlassen.
- Scans der App „Scanner“ sind in keiner Datensicherung.
