package de.chc.rechnung.ui.legal

/**
 * German end-user legal texts (first-start consent, terms, privacy notice,
 * imprint). DRAFT status: wording prepared for review by a lawyer (see the
 * project doc "Rechnungs-App – Rechtliche Verantwortung & Disclaimer").
 *
 * When the reviewed wording arrives: replace the texts, set [IS_DRAFT] to
 * false, fill [Provider] and raise [VERSION] — every user is then asked to
 * confirm again on the next start.
 *
 * No business data of the app user is stored here; [Provider] is the seller
 * of the app (standard details filled 29.11.2026, VERSION 2; lawyer review still pending).
 */
object LegalTexts {

    /** Raise whenever the terms change in substance — users must confirm again. */
    const val VERSION = 2

    const val IS_DRAFT = true

    const val DRAFT_NOTE = "ENTWURF – Texte werden vor dem Verkaufsstart rechtlich geprüft."

    object Provider {
        // Standard wording, filled 29.11.2026 (Claas's details as on coors-software.com/impressum);
        // still subject to the lawyer's review together with the texts below.
        const val NAME = "Coors Software, Inhaber Claas Coors"
        const val ADDRESS = "Zehntstraße 33, 68519 Viernheim"
        const val EMAIL = "webmaster@coors-software.com"
        const val SECURITY_EMAIL = "webmaster@coors-software.com (Betreff „Sicherheit“)"
        const val SUPPORT_END = "31. Dezember 2028"
        const val COURT = "Viernheim"
    }

    // ------------------------------------------------------------ first start

    const val WELCOME_TITLE = "Willkommen"

    const val WELCOME_TEXT =
        "Ihre Daten bleiben auf diesem Gerät. Wir als Anbieter erhalten keine Kunden-, Rechnungs- oder " +
            "Nutzungsdaten – kein Konto, keine Cloud, keine Analyse. Daraus folgt: Sie entscheiden über Ihre " +
            "Daten, und Sie tragen die Verantwortung dafür."

    const val CONFIRM_BUSINESS =
        "Ich nutze die App ausschließlich für meine gewerbliche oder selbständige berufliche Tätigkeit " +
            "(Unternehmer im Sinne von § 14 BGB)."

    const val CONFIRM_TERMS =
        "Ich habe die Nutzungsbedingungen einschließlich der Haftungsbegrenzung gelesen und akzeptiere sie."

    const val CONFIRM_RESPONSIBILITY =
        "Mir ist bewusst, dass ich selbst verantwortlich bin für: den Inhalt und die steuerliche Richtigkeit " +
            "meiner Rechnungen, die gesetzliche Aufbewahrung, den Datenschutz gegenüber meinen Kunden, den Schutz " +
            "dieses Geräts und regelmäßige Datensicherungen. Die App ist ein Werkzeug und ersetzt keine Steuer- " +
            "oder Rechtsberatung."

    // ------------------------------------------------------------ short notes in the app

    const val NOTE_COMPANY_DATA =
        "Sie sind für korrekte Pflichtangaben auf Ihren Rechnungen verantwortlich (z. B. Steuernummer, Hinweis nach § 19 UStG)."

    const val NOTE_CUSTOMERS =
        "Sie sind für die Daten Ihrer Kunden verantwortlich (DSGVO). Erfassen Sie nur, was Sie geschäftlich brauchen."

    const val NOTE_BACKUP =
        "Sichern Sie Ihre Daten regelmäßig – das liegt in Ihrer Verantwortung. Für Cloud-Ordner empfehlen wir ein " +
            "Sicherungspasswort. Die Android-Systemsicherung im Google-Konto ist für diese App abgeschaltet – Ihre " +
            "Datensicherung in der App ist also die einzige Kopie. Wenn Sie Kontor deinstallieren, werden alle Daten gelöscht, " +
            "auch die der anderen Kontor-Apps. Sichern Sie vorher."

    const val WARN_UNENCRYPTED =
        "Diese Sicherung ist nicht verschlüsselt. Jeder mit Zugriff auf den Speicherort kann Ihre Kunden- und Rechnungsdaten lesen."

    const val NOTE_TAX_EXPORT =
        "Die Datei enthält personenbezogene Daten Ihrer Kunden. Die Weitergabe erfolgt durch Sie."

    const val NOTE_E_INVOICE =
        "Die App erzeugt Rechnungen als PDF und auf Wunsch als E-Rechnung (EN 16931). " +
            "Ob und ab wann Sie E-Rechnungen ausstellen müssen, klären Sie bitte mit Ihrer Steuerberatung."

    // ------------------------------------------------------------ documents

    data class Doc(val id: String, val title: String, val body: String)

    val TERMS = Doc(
        "terms", "Nutzungsbedingungen",
        """
§ 1 Geltungsbereich
(1) Diese Bedingungen gelten für die Nutzung dieser App von ${Provider.NAME}, ${Provider.ADDRESS} („Anbieter“).
(2) Die App richtet sich ausschließlich an Unternehmer im Sinne von § 14 BGB mit Sitz in Deutschland. Mit der Bestätigung beim ersten Start versichert der Nutzer, Unternehmer zu sein.

§ 2 Leistungsbeschreibung
(1) Die App ist ein Werkzeug zum Erstellen, Verwalten und Exportieren von Rechnungen und Kundendaten auf dem Gerät des Nutzers.
(2) Sämtliche Daten werden ausschließlich lokal auf dem Gerät des Nutzers gespeichert. Der Anbieter hat keinen Zugriff auf diese Daten und verarbeitet sie nicht.
(3) Die App erzeugt Rechnungen als PDF und auf Wunsch als E-Rechnung (EN 16931). Ob und ab wann Sie E-Rechnungen ausstellen müssen, klären Sie bitte mit Ihrer Steuerberatung.
(4) Die App leistet keine Steuer-, Rechts- oder Buchhaltungsberatung. Vorlagen, Hinweise und Voreinstellungen sind unverbindliche Hilfen. Eine Zusicherung, dass die App bestimmte steuerliche oder handelsrechtliche Anforderungen (z. B. GoBD) im Einzelfall erfüllt, wird nicht abgegeben.

§ 3 Pflichten des Nutzers
Der Nutzer ist insbesondere selbst verantwortlich für
a) die inhaltliche und steuerliche Richtigkeit seiner Rechnungen einschließlich der Pflichtangaben;
b) die Erfüllung seiner Aufbewahrungs- und Dokumentationspflichten;
c) die Einhaltung des Datenschutzrechts als Verantwortlicher für die von ihm erfassten personenbezogenen Daten;
d) die Sicherung seiner Daten in angemessenen Abständen und die Sicherheit seines Geräts;
e) die Auswahl und Nutzung von Speicherorten Dritter (z. B. Cloud-Dienste) und die Verträge mit deren Anbietern;
f) das Einspielen bereitgestellter Updates.

§ 4 Nutzungsrecht
Der Nutzer erhält ein einfaches, nicht übertragbares Recht, die App für seine eigene unternehmerische Tätigkeit zu nutzen. Die Bedingungen des Vertriebsportals (z. B. Google Play) bleiben unberührt.

§ 5 Updates und Support
Der Anbieter stellt Sicherheitsupdates mindestens bis ${Provider.SUPPORT_END} kostenlos bereit. Ein Anspruch auf neue Funktionen besteht nicht.

§ 6 Mängelansprüche (kostenpflichtige Version)
Mängel sind unverzüglich nach Entdeckung in Textform mitzuteilen. Der Anbieter leistet zunächst Nacherfüllung durch Fehlerbehebung oder Bereitstellung einer neuen Version. Ansprüche wegen Mängeln verjähren in zwölf Monaten ab Bereitstellung; dies gilt nicht für Schadensersatzansprüche nach § 7 Abs. 1.

§ 7 Haftung
(1) Der Anbieter haftet unbeschränkt bei Vorsatz und grober Fahrlässigkeit, bei Verletzung von Leben, Körper oder Gesundheit, nach dem Produkthaftungsgesetz sowie im Umfang einer übernommenen Garantie.
(2) Bei einfacher Fahrlässigkeit haftet der Anbieter nur bei Verletzung einer wesentlichen Vertragspflicht (Pflicht, deren Erfüllung die ordnungsgemäße Durchführung des Vertrags erst ermöglicht und auf deren Einhaltung der Nutzer regelmäßig vertrauen darf), und zwar begrenzt auf den bei Vertragsschluss vorhersehbaren, vertragstypischen Schaden.
(3) Im Übrigen ist die Haftung ausgeschlossen.
(4) Für den Verlust von Daten haftet der Anbieter nur in Höhe des Aufwands, der bei regelmäßiger und dem Risiko angemessener Datensicherung durch den Nutzer zur Wiederherstellung erforderlich gewesen wäre.
(5) Für die kostenlose Version haftet der Anbieter nur bei Vorsatz und grober Fahrlässigkeit; Abs. 1 bleibt unberührt.
(6) Die Haftungsbegrenzungen gelten auch für Mitarbeiter und Beauftragte des Anbieters.

§ 8 Freistellung
Der Nutzer stellt den Anbieter von Ansprüchen Dritter frei, die auf einer rechtswidrigen Nutzung der App oder einer Verletzung der Pflichten nach § 3 durch den Nutzer beruhen, soweit der Nutzer dies zu vertreten hat.

§ 9 Schlussbestimmungen
Es gilt deutsches Recht unter Ausschluss des UN-Kaufrechts. Ist der Nutzer Kaufmann, juristische Person des öffentlichen Rechts oder öffentlich-rechtliches Sondervermögen, ist Gerichtsstand der Sitz des Anbieters (${Provider.COURT}); gesetzliche ausschließliche Gerichtsstände bleiben unberührt. Änderungen dieser Bedingungen werden in der App angezeigt und erfordern eine erneute Zustimmung.
        """.trimIndent()
    )

    val PRIVACY = Doc(
        "privacy", "Datenschutzhinweis",
        """
Kurzfassung
Der Anbieter verarbeitet bei der Nutzung der App keine personenbezogenen Daten. Alle Kunden- und Rechnungsdaten werden ausschließlich auf Ihrem Gerät gespeichert. Die App besitzt keine Berechtigung für den Internetzugriff und enthält keine Analyse-, Werbe- oder Absturzberichts-Komponenten von Drittanbietern.

Ihre Rolle
Für die personenbezogenen Daten Ihrer Kunden sind Sie Verantwortlicher im Sinne von Art. 4 Nr. 7 DSGVO. Dazu gehören insbesondere die Information Ihrer Kunden, die Löschung nach Ablauf der Aufbewahrungsfristen und angemessene Sicherheitsmaßnahmen (z. B. Bildschirmsperre, verschlüsselte Datensicherung).

Berechtigungen
Fotos: Zum Abfotografieren von Papierrechnungen und Rechnungsvordrucken öffnet die App auf Ihre Aktion die Kamera-App Ihres Geräts. Die App selbst hat keine Kamera-Berechtigung.
Kontakte: nur wenn Sie „Aus Telefonkontakten übernehmen“ wählen; gelesen wird nur der ausgewählte Kontakt.
Alle Verarbeitungen finden lokal auf dem Gerät statt.

Protokoll (GoBD)
Die App führt auf dem Gerät ein Protokoll über abgeschlossene und stornierte Rechnungen, Zahlungen, Exporte und Sicherungen. Es kann Namen von Lieferanten, Rechnungsnummern und Dateinamen enthalten. Weil es den Aufbewahrungspflichten dient, löscht die App es nicht – auch nicht, wenn ein Kunde die Löschung seiner Daten verlangt.

Fehlerbericht
Wird die App unerwartet beendet, bietet sie beim nächsten Start einen Fehlerbericht an. Er bleibt auf dem Gerät, bis Sie ihn selbst teilen, und kann zuletzt eingegebenen Text enthalten. Sie sehen ihn vor dem Teilen vollständig.

Drittanbieter, die Sie selbst nutzen
(1) Google Play: Kauf und Download erfolgen über Google; dafür ist Google verantwortlich. Die App selbst prüft keine Lizenz und stellt keine Verbindung ins Internet her.
(2) Android-Systemsicherung: Die automatische Sicherung der App-Daten in Ihrem Google-Konto ist für diese App abgeschaltet, auf allen Android-Versionen. Ab Android 12 bleibt ein direkter Umzug von Gerät zu Gerät (Kabel oder WLAN-Direktverbindung) möglich; auf älteren Geräten nutzen Sie dafür die Datensicherung der App.
(3) Speicherorte und Teilen: Wenn Sie Sicherungen oder Exporte in Cloud-Ordnern speichern oder per E-Mail versenden, gelten die Bedingungen des jeweiligen Anbieters.
Der Anbieter der App erhält in keinem dieser Fälle Daten.

Kontakt zum Anbieter
Wenn Sie uns per E-Mail kontaktieren, verarbeiten wir Ihre Angaben zur Bearbeitung der Anfrage (Art. 6 Abs. 1 lit. b bzw. f DSGVO) und löschen sie nach Abschluss, soweit keine Aufbewahrungspflicht besteht.
Verantwortlicher: ${Provider.NAME}, ${Provider.ADDRESS}, ${Provider.EMAIL}
Sie haben das Recht auf Auskunft, Berichtigung, Löschung, Einschränkung der Verarbeitung, Datenübertragbarkeit und Widerspruch (Art. 15–21 DSGVO) sowie das Recht auf Beschwerde bei einer Datenschutz-Aufsichtsbehörde.
        """.trimIndent()
    )

    val IMPRINT = Doc(
        "imprint", "Impressum / Anbieter",
        """
Anbieter dieser App
${Provider.NAME}
${Provider.ADDRESS}
E-Mail: ${Provider.EMAIL}

Sicherheitslücken melden
${Provider.SECURITY_EMAIL}
Gemeldete Schwachstellen werden geprüft und mit einem Update behoben.

Sicherheitsupdates
Kostenlos mindestens bis ${Provider.SUPPORT_END}.

Umsatzsteuer
Kleinunternehmer nach § 19 UStG – keine Umsatzsteuer-Identifikationsnummer.
        """.trimIndent()
    )

    val ALL = listOf(TERMS, PRIVACY, IMPRINT)

    fun byId(id: String): Doc? = ALL.firstOrNull { it.id == id }
}
