# Fragen an den Rechtsanwalt – Kontor und Zusatz-Apps (Stand 23.12.2026)

**Kurzfassung:** Drei Themen: Cyber Resilience Act (CRA), Barrierefreiheitsstärkungsgesetz (BFSG), Google-Play-Regeln.
Am dringendsten: (1) Gelten die CRA-Meldepflichten schon heute für uns (laut Kommission seit 11.09.2026)?
(2) Ist der Datenaustausch zwischen unseren Apps im Data-safety-Formular als „sharing“ anzugeben?
Dieses Papier gibt wieder, was die Quellen sagen, und stellt Fragen. Es zieht **keine rechtlichen Schlüsse**.

**Nicht gelesen (Lücken):**
- Verordnungstext CRA auf EUR-Lex (die Seite verlangt eine Browser-Prüfung). Alle CRA-Angaben stammen von Kommission und BSI.
  Damit ungeprüft: Bußgelder, Entlastungen bei Bußgeldern für kleine Firmen, genaue Produktklassen.
- Gesetzestext BFSG/BFSGV auf gesetze-im-internet.de (Verbindung abgebrochen). Alle BFSG-Angaben stammen von der Bundesfachstelle Barrierefreiheit.

**Unser Sachverhalt (bitte prüfen lassen):** Android-Apps einer sehr kleinen Firma, Verkauf geplant ab 31.03.2027 (Arbeitsannahme),
Angebot an Betriebe. Daten liegen auf dem Gerät; Kontor hat keine Internet-Berechtigung. Zusatz-Apps tauschen Daten direkt auf dem
Gerät mit Kontor aus. Keine Benutzerkonten. Heute nur Testverteilung.

## 1. Cyber Resilience Act (Verordnung (EU) 2024/2847)

**Was die Quellen sagen** (alle gelesen am 23.12.2026)
- Geltung: in Kraft seit 10.12.2024, voll anwendbar ab 11.12.2027, Meldepflichten (Art. 14) ab 11.09.2026.
  [Kommission, Zusammenfassung](https://digital-strategy.ec.europa.eu/en/policies/cra-summary)
- Erfasst sind Hardware- und Software-Produkte, die „in the course of a commercial activity, whether in return for payment or free
  of charge“ bereitgestellt werden. Gleiche Quelle. Laut BSI auch B2B-Software.
  [BSI](https://www.bsi.bund.de/DE/Themen/Unternehmen-und-Organisationen/Informationen-und-Empfehlungen/Cyber_Resilience_Act/cyber_resilience_act_node.html)
- Herstellerpflichten: Risikobewertung, technische Dokumentation, Konformitätsbewertung, EU-Konformitätserklärung, CE-Zeichen,
  Angabe des Supportzeitraums (Enddatum beim Kauf), Behandlung von Schwachstellen.
  [Kommission, Hersteller](https://digital-strategy.ec.europa.eu/en/policies/cra-manufacturers)
- Supportzeitraum laut BSI „in der Regel fünf Jahre“. Bei den meisten Produkten Selbstbewertung.
- Meldungen: Frühwarnung binnen 24 Stunden, Meldung binnen 72 Stunden, Abschlussbericht; über die ENISA-Plattform.
  Gilt auch für Produkte, die vor dem 11.12.2027 auf den Markt kamen.
  [Kommission, Meldepflichten](https://digital-strategy.ec.europa.eu/en/policies/cra-reporting)
- Kleine Firmen: Schulungen, Beratung, Fördermittel; die Kommission **kann** eine vereinfachte technische Dokumentation für
  Kleinst- und Kleinunternehmen vorgeben. [Kommission, KMU](https://digital-strategy.ec.europa.eu/en/policies/cra-msmes)

**Unklar und Fragen**
1. Fällt eine Offline-App, deren Apps untereinander nur auf dem Gerät Daten austauschen, unter den CRA?
2. Ist unsere kostenlose Testverteilung schon eine „Bereitstellung auf dem Markt“? Gelten damit die Meldepflichten schon jetzt?
3. Fällt eine unserer Apps (Rechnungen, Scanner) in eine „wichtige“ oder „kritische“ Produktklasse (Anhang III/IV,
   Durchführungsverordnung (EU) 2025/2392)?
4. Welchen Supportzeitraum müssen wir zusagen, und was folgt daraus für ein Ein-Personen-Unternehmen (Nachfolge, Einstellung)?
5. Welche Erleichterungen gelten für Kleinstunternehmen, auch bei Bußgeldern?
6. Braucht jede App eine eigene Konformitätserklärung und eigene Unterlagen, oder reicht eine für die Familie?

## 2. Barrierefreiheitsstärkungsgesetz (BFSG)

**Was die Quelle sagt** ([Bundesfachstelle, FAQ](https://www.bundesfachstelle-barrierefreiheit.de/DE/Barrierefreiheitsstaerkungsgesetz/FAQ/faq_node),
gelesen am 23.12.2026)
- Es gilt seit 28.06.2025 für bestimmte Produkte und Dienstleistungen, „die von Verbraucherinnen und Verbrauchern genutzt werden“.
- „Dienstleistungen, die ausschließlich Bereich B2B (Business to Business) angeboten werden, sollten also nicht vom BFSG betroffen sein.“
- Kleinstunternehmen (weniger als zehn Beschäftigte und höchstens 2 Millionen Euro Jahresumsatz oder Bilanzsumme) sind bei
  **Dienstleistungen** ausgenommen; bei **Produkten** nicht.
- Dienstleistungen im elektronischen Geschäftsverkehr (Websites oder Apps zum Abschluss von Verbraucherverträgen) sind erfasst.
  Eine rein informierende Website „sollte“ nicht darunter fallen.

**Unklar und Fragen**
1. Ist eine gekaufte App Produkt, Dienstleistung oder keines von beiden im Sinn von § 1 BFSG?
2. Wie müssen wir „nur für Betriebe“ kenntlich machen, damit es trägt (Play-Eintrag, Website, Nutzungsbedingungen)?
   Reicht das, obwohl Google Play auch Privatpersonen den Kauf erlaubt?
3. Zählt ein Kleinunternehmer, der privat und geschäftlich kauft, als Verbraucher?
4. Wird unsere Website mit Bestell- oder Kaufmöglichkeit zum „elektronischen Geschäftsverkehr“?

## 3. Google Play

**Was die Quellen sagen** (Play-Console-Hilfe, gelesen am 23.12.2026)
- Data safety: Das Formular und ein Link zur Datenschutzerklärung sind auch nötig, wenn keine Daten erhoben werden. Rein lokale
  Verarbeitung muss nicht angegeben werden. **Aber:** „On-device transfer to another app … you must disclose data sharing … even if
  your app does not transmit the data off the user’s device.“ Ausnahmen u. a. für „service provider“ und vom Nutzer ausgelöste
  Übertragungen; „third party“ ist eine andere Organisation als der Anbieter.
  [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469)
- Eine Datenschutzerklärung gehört in den Store-Eintrag **und** in die App.
  [User Data](https://support.google.com/googleplay/android-developer/answer/10144311)
- Konto- und Datenlöschung ist Pflicht, wenn man in der App ein Konto anlegen kann; die neuen Löschfragen im Formular beantworten
  alle Entwickler. [Kontolöschung](https://support.google.com/googleplay/android-developer/answer/13327111)
- Persönliche Konten (angelegt nach dem 13.11.2023): geschlossener Test mit mindestens zwölf Testern über 14 Tage vor der
  Veröffentlichung. [Testpflicht](https://support.google.com/googleplay/android-developer/answer/14151465)
- Angezeigt werden rechtlicher Name, Land und E-Mail; bei Verkauf die volle Anschrift; im EWR auch der Händlerstatus.
  Organisationskonten brauchen eine D-U-N-S-Nummer.
  [Kontoangaben](https://support.google.com/googleplay/android-developer/answer/13628312)
- Zu Datensicherung haben wir in den gelesenen Seiten keine eigene Play-Vorgabe gefunden (nicht vollständig geprüft).

**Unklar und Fragen**
1. Gelten unsere eigenen Apps untereinander als „sharing“? Unser Stand: gleicher Anbieter, Übertragung auf dem Gerät.
2. Konto als Person oder als Firma? Folgen für Anschrift, Haftung, Testpflicht und Händlerstatus.
3. Wie muss die Datenschutzerklärung für eine App ohne Datenerhebung aussehen (auch Kontakte-Zugriff in Kontor, Kalender in
   Termine, Kamera im Scanner)?
4. Wer haftet, wenn Nutzer Daten verlieren (Deinstallation löscht alles; Sicherung liegt in der Verantwortung des Nutzers)?
   Welche Hinweise müssen in App und Bedingungen stehen?
