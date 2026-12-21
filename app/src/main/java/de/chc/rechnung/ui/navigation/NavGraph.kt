package de.chc.rechnung.ui.navigation

sealed class Screen(val route: String) {
    /** 0.7.2: start screen ("Home"). */
    data object Home : Screen("home")
    /** 743 (menu B, Claas 17.12.2026): the five areas of level 0 – Start (= Home), Verkauf, Kunden, Geld, Betrieb. */
    data object Verkauf : Screen("verkauf")
    data object Geld : Screen("geld")
    data object Betrieb : Screen("betrieb")
    /** 743: Einstellungen opened on the "App" tab (Mehr → Darstellung). */
    data object SettingsDisplay : Screen("settings/display")
    data object Invoices : Screen("invoices")
    data object InvoiceEditor : Screen("invoices/{invoiceId}") {
        fun withId(invoiceId: Long) = "invoices/$invoiceId"
        const val NEW_ID = 0L
    }
    data object InvoicePreview : Screen("invoices/{invoiceId}/preview") {
        fun withId(invoiceId: Long) = "invoices/$invoiceId/preview"
    }
    /** 730: recurring invoices ("recurring" prefix avoids clashing with "invoices/{invoiceId}"). */
    data object Recurring : Screen("recurring")
    data object RecurringEditor : Screen("recurring/{id}") {
        fun withId(id: Long) = "recurring/$id"
    }
    data object Orders : Screen("orders")
    data object OrderEditor : Screen("orders/{orderId}") {
        fun withId(orderId: Long) = "orders/$orderId"
        const val NEW_ID = 0L
    }
    data object Offers : Screen("offers")
    data object OfferEditor : Screen("offers/{offerId}") {
        fun withId(offerId: Long) = "offers/$offerId"
        const val NEW_ID = 0L
    }
    data object Customers : Screen("customers")
    data object CustomerEditor : Screen("customers/{customerId}") {
        fun withId(customerId: Long) = "customers/$customerId"
        const val NEW_ID = 0L
    }
    data object Products : Screen("products")
    data object ProductEditor : Screen("products/{productId}") {
        fun withId(productId: Long) = "products/$productId"
        const val NEW_ID = 0L
    }
    data object Categories : Screen("categories")
    data object Templates : Screen("templates")
    data object TemplateEditor : Screen("templates/{templateId}") {
        fun withId(templateId: Long) = "templates/$templateId"
        const val NEW_ID = 0L
    }
    data object Settings : Screen("settings")
    /** 768: the company data opened from an invoice that cannot be finalized yet; returns there after saving. */
    data object SettingsForInvoice : Screen("settings/for-invoice")
    data object Basisdaten : Screen("settings/basisdaten")
    data object Catalog : Screen("settings/basisdaten/catalog/{catalogName}") {
        fun withName(catalogName: String) = "settings/basisdaten/catalog/${android.net.Uri.encode(catalogName)}"
    }
    data object ImportInvoice : Screen("import-invoice/{customerId}") {
        fun withCustomer(customerId: Long) = "import-invoice/$customerId"
    }
    data object ImportedInvoice : Screen("imported/{invoiceId}") {
        fun withId(invoiceId: Long) = "imported/$invoiceId"
    }
    data object CustomerHistory : Screen("customers/{customerId}/history") {
        fun withId(customerId: Long) = "customers/$customerId/history"
    }
    data object Backup : Screen("settings/backup")
    data object ExportLog : Screen("settings/backup/log")
    data object BackupWizard : Screen("settings/backup/setup")
    data object TestArea : Screen("settings/test")
    data object ReceivedInvoices : Screen("settings/received")
    data object ReceivedInvoice : Screen("settings/received/{id}") {
        fun withId(id: Long) = "settings/received/$id"
    }
    data object TaxExport : Screen("settings/tax-export")
    data object PcExport : Screen("settings/pc-export")
    data object NumberFormats : Screen("settings/number-formats")
    data object Datev : Screen("settings/datev")
    data object Belege : Screen("belege")
    data object BelegeStatements : Screen("belege/statements")
    /** 749 (Z): a statement received through „Teilen“. */
    data object EingangKontoauszug : Screen("eingang/kontoauszug")
    data object Expense : Screen("belege/expense/{id}") {
        fun withId(id: Long) = "belege/expense/$id"
    }
    data object Statement : Screen("belege/statement/{id}") {
        fun withId(id: Long) = "belege/statement/$id"
    }
    /** 736: module "Zeiten & Projekte". */
    data object Zeiten : Screen("zeiten")
    data object ZeitenProject : Screen("zeiten/project/{id}") {
        fun withId(id: Long) = "zeiten/project/$id"
    }
    data object ZeitenProjectEdit : Screen("zeiten/project/{id}/edit") {
        fun withId(id: Long) = "zeiten/project/$id/edit"
    }
    /** 737: „Nicht abgerechnete Stunden“ over all projects. */
    data object ZeitenOpen : Screen("zeiten/open")
    data object ZeitenEntry : Screen("zeiten/entry/{id}/{projectId}") {
        fun withId(id: Long, projectId: Long = 0L) = "zeiten/entry/$id/$projectId"
    }
    /** 742 (stream B): industry packages – choice (C22) and setup questions. */
    data object Pakete : Screen("pakete")
    /** 745: switchable modules (Belege & Ausgaben). */
    data object Zusatzbereiche : Screen("settings/modules")
    /** 745: "Umstieg auf Kontor" assistant (level A). */
    data object Umstieg : Screen("umstieg")
    /** 747 (module session, block 1): Umstieg level B – import from Excel/CSV; art = KUNDEN, ARTIKEL or RECHNUNGEN. */
    data object UmstiegImport : Screen("umstieg/import/{art}") { fun of(art: String) = "umstieg/import/$art" }
    /** 746: „Offene Posten“ under Geld (replaces the preset invoice filters „Offen“/„Überfällig“ and the entry „Mahnungen“). */
    data object OffenePosten : Screen("geld/offen")
    // Stream D (module session): first start, re-openable from Hilfe.
    data object ErsteSchritte : Screen("erste-schritte")
    data object Rundgang : Screen("erste-schritte/rundgang")
    data object Training : Screen("erste-schritte/training")
    data object Einrichtung : Screen("erste-schritte/einrichtung")
    data object PaketSetup : Screen("pakete/{id}") {
        fun withId(id: String) = "pakete/" + android.net.Uri.encode(id)
    }
    data object ContactsTransfer : Screen("contacts-transfer")
    data object Legal : Screen("settings/legal")
    data object LegalDoc : Screen("settings/legal/{docId}") {
        fun withDoc(docId: String) = "settings/legal/$docId"
    }
}
