package de.chc.rechnung.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Adds the "configurable attribute" feature (Phase 1) on top of the original
 * schema, without discarding any customers/products/invoices that already
 * exist on the device: two new tables ([AttributeCategory], [AttributeOption]),
 * a new `attributeValuesJson` column on `products`, and both a new
 * `attributeValuesJson` column and a new `sourceProductId` column (plus its
 * foreign key to `products`) on `invoice_line_items`.
 *
 * `invoice_line_items` has to be fully recreated (rename-old / create-new /
 * copy-across / drop-old) rather than just `ALTER TABLE ... ADD COLUMN`,
 * because SQLite cannot add a foreign key constraint to an already-existing
 * table — only `products`, which gains no new foreign key, can use a plain
 * `ADD COLUMN`.
 *
 * Written by hand and matched carefully against the [Product] / [InvoiceLineItem]
 * / [AttributeCategory] / [AttributeOption] entity definitions (including the
 * `@ColumnInfo(defaultValue = ...)` annotations added alongside this file),
 * since this sandbox has no Android SQLite/Room instance to actually run the
 * migration against. If the app fails to launch right after this update with
 * a "Migration didn't properly handle..." or similar Room/SQLite error,
 * that's this file — report the exact error and it can be fixed quickly; as
 * a last resort, clearing the app's storage once (Settings → Apps →
 * Rechnungen → Storage → "Daten löschen") gets it running again, which is no
 * worse than the previous destructive-migration behaviour this replaces.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `attribute_categories` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `valueType` TEXT NOT NULL,
                `unit` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `attribute_options` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `categoryId` INTEGER NOT NULL,
                `label` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                FOREIGN KEY(`categoryId`) REFERENCES `attribute_categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_attribute_options_categoryId` ON `attribute_options` (`categoryId`)")

        // products: no new foreign key, so a plain ADD COLUMN is schema-safe.
        db.execSQL("ALTER TABLE `products` ADD COLUMN `attributeValuesJson` TEXT NOT NULL DEFAULT '{}'")

        // invoice_line_items: gains a foreign key (sourceProductId -> products),
        // which SQLite can only express by recreating the table.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `invoice_line_items_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `invoiceId` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                `description` TEXT NOT NULL,
                `quantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `unitPriceNet` REAL NOT NULL,
                `taxRateType` TEXT NOT NULL,
                `attributeValuesJson` TEXT NOT NULL DEFAULT '{}',
                `sourceProductId` INTEGER,
                FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`sourceProductId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `invoice_line_items_new`
                (id, invoiceId, position, description, quantity, unit, unitPriceNet, taxRateType, attributeValuesJson, sourceProductId)
            SELECT id, invoiceId, position, description, quantity, unit, unitPriceNet, taxRateType, '{}', NULL
            FROM `invoice_line_items`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `invoice_line_items`")
        db.execSQL("ALTER TABLE `invoice_line_items_new` RENAME TO `invoice_line_items`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoice_line_items_invoiceId` ON `invoice_line_items` (`invoiceId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoice_line_items_sourceProductId` ON `invoice_line_items` (`sourceProductId`)")
    }
}

/**
 * Adds the whole-invoice discount percentage (0/5/10/…/50, see
 * [de.chc.rechnung.domain.TaxCalculator]). `invoices` has no foreign key of
 * its own that would force a table recreation, so a plain `ADD COLUMN`
 * (matched by `@ColumnInfo(defaultValue = "0")` on [Invoice.discountPercent])
 * is schema-safe here.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `discountPercent` INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Adds, on top of v3: the per-customer/per-invoice [Customer.taxRelevant] /
 * [Invoice.taxRelevant] flag, an optional per-invoice delivery address
 * ([Invoice.deliveryAddressEnabled] and its four text fields), and the new
 * `payments` table backing payment tracking ([de.chc.rechnung.data.Payment]).
 * None of the touched tables (`customers`, `invoices`) gain a new foreign
 * key, so plain `ADD COLUMN` is schema-safe for them; `payments` is a brand
 * new table with its own foreign key to `invoices`, which — unlike adding a
 * foreign key to an *existing* table — `CREATE TABLE` can express directly,
 * with no rename/recreate dance needed.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `taxRelevant` INTEGER NOT NULL DEFAULT 1")

        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `taxRelevant` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deliveryAddressEnabled` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deliveryName` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deliveryStreet` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deliveryPostalCode` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deliveryCity` TEXT NOT NULL DEFAULT ''")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `payments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `invoiceId` INTEGER NOT NULL,
                `amount` REAL NOT NULL,
                `date` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_invoiceId` ON `payments` (`invoiceId`)")
    }
}

/**
 * Adds the optional Vordruck-background-photo feature: a single nullable
 * column on `invoice_templates`. Nullable with no SQL default (matching the
 * entity's plain `val backgroundImagePath: String? = null` — a Kotlin-level
 * default only, not a `@ColumnInfo(defaultValue = ...)`), so the plain
 * `ADD COLUMN ... TEXT` below (no `NOT NULL`, no `DEFAULT`) matches exactly.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoice_templates` ADD COLUMN `backgroundImagePath` TEXT")
    }
}

/**
 * Adds importing of older invoices written outside the app (see
 * [Invoice.isImported]): one non-null flag with a default, two nullable
 * columns. `invoices` gains no foreign key, so plain `ADD COLUMN` is safe.
 * Verified against Room's exported schema 6 by a migration test.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `isImported` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `importedGrossTotal` REAL")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `attachmentPath` TEXT")
    }
}

/**
 * Adds payment type, installments and an explicit first due date to invoices.
 * Existing invoices become "one transfer payment" with no stored due date, so
 * they keep using invoiceDate + paymentTermsDays exactly as before.
 * Verified against Room's exported schema 7 by a migration test.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `paymentType` TEXT NOT NULL DEFAULT 'TRANSFER'")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `installmentCount` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `installmentInterval` TEXT NOT NULL DEFAULT 'MONTHLY'")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `firstDueDate` INTEGER")
    }
}

/**
 * Adds optional overlay settings to templates (fixed pre-printed rows, amounts
 * without "€", line spacing) — used by the paper-form Vordruck. One nullable
 * column; verified against Room's exported schema 8 by a migration test.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoice_templates` ADD COLUMN `overlayOptionsJson` TEXT")
    }
}

/**
 * Invoice numbers in the "YYYY-NNN" scheme: year and running number get their
 * own columns (numeric sorting, next number per year). Existing numbers that
 * already look like "YYYY-N…" are split into the new columns so the yearly
 * series continues above them; all other numbers keep null there.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `invoiceYear` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `invoiceSeq` INTEGER")
        db.execSQL(
            "UPDATE `invoices` SET `invoiceYear` = CAST(substr(`invoiceNumber`, 1, 4) AS INTEGER), " +
                "`invoiceSeq` = CAST(substr(`invoiceNumber`, 6) AS INTEGER) " +
                "WHERE `isImported` = 0 AND `invoiceNumber` GLOB '[0-9][0-9][0-9][0-9]-[0-9]*' " +
                "AND substr(`invoiceNumber`, 6) NOT GLOB '*[^0-9]*'"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_invoiceYear_invoiceSeq` ON `invoices` (`invoiceYear`, `invoiceSeq`)")
    }
}

/**
 * 0.6.1: customer number (unique), separate house number fields, number series
 * per device, customer number snapshot and storno reference on invoices.
 * Existing "Straße & Hausnummer" texts are split into street + number where a
 * number is recognisable at the end ("Hauptstraße 1a" → "Hauptstraße" / "1a");
 * anything else stays unchanged in the street field.
 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `houseNumber` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `customerNumber` TEXT")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customers_customerNumber` ON `customers` (`customerNumber`)")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deliveryHouseNumber` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `numberSeries` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `customerNumber` TEXT")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `cancelsInvoiceId` INTEGER")
        splitHouseNumbers(db, "customers", "street", "houseNumber")
        splitHouseNumbers(db, "invoices", "deliveryStreet", "deliveryHouseNumber")
    }

    private fun splitHouseNumbers(db: SupportSQLiteDatabase, table: String, streetCol: String, numberCol: String) {
        val updates = mutableListOf<Triple<Long, String, String>>()
        db.query("SELECT id, `$streetCol` FROM `$table` WHERE `$streetCol` <> ''").use { c ->
            while (c.moveToNext()) {
                val (street, number) = de.chc.rechnung.domain.Address.split(c.getString(1))
                if (number.isNotEmpty()) updates += Triple(c.getLong(0), street, number)
            }
        }
        for ((id, street, number) in updates) {
            db.execSQL("UPDATE `$table` SET `$streetCol` = ?, `$numberCol` = ? WHERE id = ?", arrayOf<Any>(street, number, id))
        }
    }
}

/**
 * Adds the "Aufträge & Lieferungen" pilot module (D5): `orders` and
 * `order_line_items`, new tables with no prior data to migrate. `orders`
 * gains no data from any existing table, so this is purely additive.
 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `orders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `customerId` INTEGER NOT NULL,
                `orderDate` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `deliveryAddressEnabled` INTEGER NOT NULL,
                `deliveryName` TEXT NOT NULL,
                `deliveryStreet` TEXT NOT NULL,
                `deliveryHouseNumber` TEXT NOT NULL,
                `deliveryPostalCode` TEXT NOT NULL,
                `deliveryCity` TEXT NOT NULL,
                `bestaetigtAt` INTEGER,
                `unterwegsAt` INTEGER,
                `geliefertAt` INTEGER,
                `cancelledAt` INTEGER,
                `invoiceId` INTEGER,
                FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_orders_customerId` ON `orders` (`customerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_orders_invoiceId` ON `orders` (`invoiceId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `order_line_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `orderId` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                `description` TEXT NOT NULL,
                `quantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `unitPriceNet` REAL NOT NULL,
                `taxRateType` TEXT NOT NULL,
                `attributeValuesJson` TEXT NOT NULL DEFAULT '{}',
                `sourceProductId` INTEGER,
                FOREIGN KEY(`orderId`) REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`sourceProductId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_order_line_items_orderId` ON `order_line_items` (`orderId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_order_line_items_sourceProductId` ON `order_line_items` (`sourceProductId`)")
    }
}

/**
 * Adds the "Angebote" module: `offers` and `offer_line_items`, new tables
 * with no prior data to migrate (purely additive, like [MIGRATION_10_11]).
 */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `offers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `customerId` INTEGER NOT NULL,
                `offerDate` INTEGER NOT NULL,
                `validUntil` INTEGER NOT NULL,
                `introText` TEXT NOT NULL,
                `closingText` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `deliveryAddressEnabled` INTEGER NOT NULL,
                `deliveryName` TEXT NOT NULL,
                `deliveryStreet` TEXT NOT NULL,
                `deliveryHouseNumber` TEXT NOT NULL,
                `deliveryPostalCode` TEXT NOT NULL,
                `deliveryCity` TEXT NOT NULL,
                `offerNumber` TEXT,
                `offerYear` INTEGER,
                `offerSeq` INTEGER,
                `numberSeries` TEXT NOT NULL,
                `acceptedAt` INTEGER,
                `rejectedAt` INTEGER,
                `invoiceId` INTEGER,
                FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offers_customerId` ON `offers` (`customerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offers_invoiceId` ON `offers` (`invoiceId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `offer_line_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `offerId` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                `description` TEXT NOT NULL,
                `quantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `unitPriceNet` REAL NOT NULL,
                `taxRateType` TEXT NOT NULL,
                `attributeValuesJson` TEXT NOT NULL DEFAULT '{}',
                `sourceProductId` INTEGER,
                FOREIGN KEY(`offerId`) REFERENCES `offers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`sourceProductId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offer_line_items_offerId` ON `offer_line_items` (`offerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offer_line_items_sourceProductId` ON `offer_line_items` (`sourceProductId`)")
    }
}

/**
 * Adds the structured unit model (0.7, F5): a `units` table seeded with the
 * common German units (same list as [de.chc.rechnung.domain.UnitSeeds], kept
 * in sync by hand since a migration must not depend on later Kotlin code),
 * and `products.unitId` referencing it. Existing free-text `products.unit`
 * labels are matched to a seeded unit by exact label; anything unmatched
 * (Steven's own wording) becomes a new custom unit of type COUNT rather than
 * failing the migration.
 *
 * Deliberately NOT touched: `unit` on invoice/order/offer line items stays a
 * free-text snapshot, like every other line-item field (price, attribute
 * values) — it's a copy taken when the line was added, not a live reference
 * to the catalog, so it needs no `unitId` and nothing here changes its
 * behaviour.
 */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `units` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `label` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `isCustom` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL
            )
            """.trimIndent()
        )

        val seeds = listOf(
            "Stück" to "COUNT", "Sack" to "COUNT", "Palette" to "COUNT",
            "Stunde" to "TIME", "Tag" to "TIME",
            "m" to "LENGTH", "km" to "LENGTH",
            "m²" to "AREA",
            "m³" to "VOLUME", "Ster" to "VOLUME", "Raummeter" to "VOLUME", "Schüttraummeter" to "VOLUME", "l" to "VOLUME",
            "kg" to "WEIGHT", "t" to "WEIGHT",
            "pauschal" to "FLAT"
        )
        val nextSort = mutableMapOf<String, Int>()
        fun insertUnit(label: String, type: String, isCustom: Boolean): Long {
            val sort = nextSort.getOrDefault(type, 0)
            db.execSQL("INSERT INTO `units` (`label`, `type`, `isCustom`, `sortOrder`) VALUES (?, ?, ?, ?)", arrayOf<Any>(label, type, if (isCustom) 1 else 0, sort))
            nextSort[type] = sort + 1
            var id = 0L
            db.query("SELECT `id` FROM `units` WHERE `label` = ? AND `type` = ?", arrayOf<Any>(label, type)).use { c -> if (c.moveToLast()) id = c.getLong(0) }
            return id
        }
        for ((label, type) in seeds) insertUnit(label, type, isCustom = false)

        db.execSQL("ALTER TABLE `products` ADD COLUMN `unitId` INTEGER NOT NULL DEFAULT 0")

        val labels = mutableListOf<String>()
        db.query("SELECT DISTINCT `unit` FROM `products`").use { c -> while (c.moveToNext()) labels += c.getString(0) }
        for (label in labels) {
            var unitId = 0L
            db.query("SELECT `id` FROM `units` WHERE `label` = ?", arrayOf<Any>(label)).use { c -> if (c.moveToFirst()) unitId = c.getLong(0) }
            if (unitId == 0L) unitId = insertUnit(label, "COUNT", isCustom = true)
            db.execSQL("UPDATE `products` SET `unitId` = ? WHERE `unit` = ?", arrayOf<Any>(unitId, label))
        }
    }
}

/**
 * Adds the generic price-matrix group (0.7, F1): `price_matrix_groups`.
 * Detects Steven's existing Holzart/Qualität/Lieferart categories (if
 * present — reuses [de.chc.rechnung.domain.CatalogCategories.find], the
 * same alias matching the "Basisdaten" screens already use) and creates one
 * "Brennholz" group referencing them in the same row/column/tab order the
 * old hard-wired matrix used (wood × quality × delivery). Purely additive —
 * no product or price is touched. Creates nothing if any of the three
 * catalogs doesn't exist yet (a fresh install, or one that never set up
 * Brennholz-style categories); [de.chc.rechnung.domain.PriceMatrixGroups.ensureBrennholz]
 * covers that case later if the categories appear afterwards.
 */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `price_matrix_groups` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `unitId` INTEGER NOT NULL,
                `defaultTaxRate` TEXT NOT NULL,
                `axis0CategoryId` INTEGER NOT NULL,
                `axis1CategoryId` INTEGER,
                `axis2CategoryId` INTEGER,
                `sortOrder` INTEGER NOT NULL,
                FOREIGN KEY(`unitId`) REFERENCES `units`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`axis0CategoryId`) REFERENCES `attribute_categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`axis1CategoryId`) REFERENCES `attribute_categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`axis2CategoryId`) REFERENCES `attribute_categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_matrix_groups_unitId` ON `price_matrix_groups` (`unitId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_matrix_groups_axis0CategoryId` ON `price_matrix_groups` (`axis0CategoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_matrix_groups_axis1CategoryId` ON `price_matrix_groups` (`axis1CategoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_matrix_groups_axis2CategoryId` ON `price_matrix_groups` (`axis2CategoryId`)")

        val categories = mutableListOf<de.chc.rechnung.data.AttributeCategory>()
        db.query("SELECT `id`, `name`, `valueType`, `unit`, `sortOrder` FROM `attribute_categories`").use { c ->
            while (c.moveToNext()) {
                categories += de.chc.rechnung.data.AttributeCategory(
                    id = c.getLong(0), name = c.getString(1),
                    valueType = de.chc.rechnung.data.CategoryValueType.valueOf(c.getString(2)),
                    unit = c.getString(3), sortOrder = c.getInt(4)
                )
            }
        }
        val wood = de.chc.rechnung.domain.CatalogCategories.find(categories, de.chc.rechnung.domain.CatalogCategories.WOOD_TYPE)
        val quality = de.chc.rechnung.domain.CatalogCategories.find(categories, de.chc.rechnung.domain.CatalogCategories.QUALITY)
        val delivery = de.chc.rechnung.domain.CatalogCategories.find(categories, de.chc.rechnung.domain.CatalogCategories.DELIVERY_OPTION)
        if (wood != null && quality != null && delivery != null) {
            var sterUnitId = 0L
            db.query("SELECT `id` FROM `units` WHERE `label` = 'Ster' AND `type` = 'VOLUME' LIMIT 1").use { c -> if (c.moveToFirst()) sterUnitId = c.getLong(0) }
            db.execSQL(
                "INSERT INTO `price_matrix_groups` (`name`, `unitId`, `defaultTaxRate`, `axis0CategoryId`, `axis1CategoryId`, `axis2CategoryId`, `sortOrder`) VALUES (?, ?, 'REDUCED', ?, ?, ?, 0)",
                arrayOf<Any>("Brennholz", sterUnitId, wood.id, quality.id, delivery.id)
            )
        }
    }
}

/**
 * Adds the recipient/issuer snapshot columns on `invoices` (pre-launch audit, H1) - see the
 * field doc on `Invoice.customerSnapshotJson`. Purely additive, both columns nullable: existing
 * finalized invoices keep rendering from a live read (the fallback `InvoiceRenderDataLoader`
 * already needs for drafts), new ones get a snapshot from the next time they're finalized.
 * Nothing here can touch an already-finalized invoice's content, only add two null columns to it.
 */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `customerSnapshotJson` TEXT")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `issuerSnapshotJson` TEXT")
    }
}

/**
 * Room 15 → 16: `invoices.attributeSnapshotJson` — attribute labels frozen at finalization,
 * see the field doc on `Invoice.attributeSnapshotJson`. Purely additive and nullable.
 */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `attributeSnapshotJson` TEXT")
    }
}

/** Room 16 -> 17 (0.7.1): `invoices.paymentTerms` (Zahlungsziel), default DAYS = previous behaviour. */
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `paymentTerms` TEXT NOT NULL DEFAULT 'DAYS'")
    }
}

/** Room 17 -> 18 (0.8.0): `reminders` (Mahnwesen: Zahlungserinnerung, 1. and 2. Mahnung per invoice). */
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `invoiceId` INTEGER NOT NULL, " +
                "`level` INTEGER NOT NULL, `date` INTEGER NOT NULL, `deadline` INTEGER NOT NULL, `fee` REAL NOT NULL, `openAmount` REAL NOT NULL, " +
                "FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_invoiceId` ON `reminders` (`invoiceId`)")
    }
}

/** 0.9.0: Leitweg-ID (buyer reference) for e-invoices to public authorities. */
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE customers ADD COLUMN buyerReference TEXT NOT NULL DEFAULT ''")
    }
}

/** 0.9.1: received e-invoices (receiving obligation, see EInvoiceReader). */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `received_invoices` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `storedName` TEXT NOT NULL, " +
                "`originalName` TEXT NOT NULL, `receivedAt` INTEGER NOT NULL, `sellerName` TEXT NOT NULL, `number` TEXT NOT NULL, " +
                "`issueDate` INTEGER, `dueDate` INTEGER, `grandTotal` REAL, `currency` TEXT NOT NULL, `syntax` TEXT NOT NULL, " +
                "`sourceKind` TEXT NOT NULL, `isCreditNote` INTEGER NOT NULL, `paid` INTEGER NOT NULL)"
        )
    }
}

/** 0.9.3: gap-free delivery-note numbers per order (LS-YYYY-NNN); § 19 status frozen on finished offers. */
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orders ADD COLUMN deliveryNoteNumber TEXT")
        db.execSQL("ALTER TABLE orders ADD COLUMN deliveryNoteYear INTEGER")
        db.execSQL("ALTER TABLE orders ADD COLUMN deliveryNoteSeq INTEGER")
        db.execSQL("ALTER TABLE orders ADD COLUMN deliveryNoteSeries TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE offers ADD COLUMN kleinunternehmerAtIssue INTEGER")
    }
}

/** 0.9.5: house number required, unless the user confirms there is none. */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE customers ADD COLUMN noHouseNumber INTEGER NOT NULL DEFAULT 0")
    }
}

/** 0.9.5: customer drafts ("Als Entwurf speichern"). */
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE customers ADD COLUMN isDraft INTEGER NOT NULL DEFAULT 0")
    }
}

/** 0.9.6: module "Belege & Ausgaben" – receipts (expenses) and bank statements. New tables only. */
val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` INTEGER NOT NULL, `supplier` TEXT NOT NULL, `receiptNumber` TEXT NOT NULL, `gross` REAL NOT NULL, `taxRate` TEXT NOT NULL, `category` TEXT NOT NULL, `paidWith` TEXT NOT NULL, `note` TEXT NOT NULL, `fileName` TEXT, `inputTaxDeductible` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_date` ON `expenses` (`date`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `bank_statements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `year` INTEGER NOT NULL, `month` INTEGER NOT NULL, `accountLabel` TEXT NOT NULL, `fileName` TEXT NOT NULL, `addedAt` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_statements_year_month` ON `bank_statements` (`year`, `month`)")
    }
}
