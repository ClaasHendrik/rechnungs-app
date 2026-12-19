package de.chc.rechnung.einkauf

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Schema 39 (Z): Einkauf + Lager tables (generated below from Room's schema 39) + received_invoices.purchaseOrderId. */
val MIGRATION_38_39 = object : Migration(38, 39) {
    override fun migrate(db: SupportSQLiteDatabase) {
        SQL.forEach { db.execSQL(it) }
    }
    private val SQL = listOf(
        "CREATE TABLE IF NOT EXISTS `supplier_details` (`contactId` INTEGER NOT NULL, `ourCustomerNumber` TEXT NOT NULL, `orderEmail` TEXT NOT NULL, `orderPhone` TEXT NOT NULL, `contactPerson` TEXT NOT NULL, `deliveryTerms` TEXT NOT NULL, `minOrderNet` REAL, `deliveryDays` INTEGER, `paymentTermsDays` INTEGER, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`contactId`), FOREIGN KEY(`contactId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE TABLE IF NOT EXISTS `product_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `supplierId` INTEGER NOT NULL, `supplierItemNumber` TEXT NOT NULL, `purchasePriceNet` REAL NOT NULL, `packUnit` TEXT NOT NULL, `packQuantity` REAL NOT NULL DEFAULT 1.0, `preferred` INTEGER NOT NULL, `priceDate` INTEGER, `notes` TEXT NOT NULL, `leadTimeDays` INTEGER, `lastPaidNet` REAL, `lastPaidDate` INTEGER, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`supplierId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_product_sources_productId` ON `product_sources` (`productId`)",
        "CREATE INDEX IF NOT EXISTS `index_product_sources_supplierId` ON `product_sources` (`supplierId`)",
        "CREATE TABLE IF NOT EXISTS `purchase_orders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `number` TEXT NOT NULL, `year` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `supplierId` INTEGER NOT NULL, `orderDate` INTEGER NOT NULL, `expectedDate` INTEGER, `status` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`supplierId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        "CREATE INDEX IF NOT EXISTS `index_purchase_orders_supplierId` ON `purchase_orders` (`supplierId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_orders_number` ON `purchase_orders` (`number`)",
        "CREATE INDEX IF NOT EXISTS `index_purchase_orders_year_seq` ON `purchase_orders` (`year`, `seq`)",
        "CREATE TABLE IF NOT EXISTS `purchase_order_lines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `orderId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `productId` INTEGER, `description` TEXT NOT NULL, `quantity` REAL NOT NULL, `unit` TEXT NOT NULL, `unitPriceNet` REAL NOT NULL, `taxRate` TEXT NOT NULL, `receivedQuantity` REAL NOT NULL DEFAULT 0.0, `supplierItemNumber` TEXT NOT NULL, FOREIGN KEY(`orderId`) REFERENCES `purchase_orders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        "CREATE INDEX IF NOT EXISTS `index_purchase_order_lines_orderId` ON `purchase_order_lines` (`orderId`)",
        "CREATE INDEX IF NOT EXISTS `index_purchase_order_lines_productId` ON `purchase_order_lines` (`productId`)",
        "CREATE TABLE IF NOT EXISTS `received_invoice_splits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `receivedInvoiceId` INTEGER NOT NULL, `lineIndex` INTEGER NOT NULL, `kind` TEXT NOT NULL, `purchaseOrderId` INTEGER, `suggested` INTEGER NOT NULL, FOREIGN KEY(`receivedInvoiceId`) REFERENCES `received_invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`purchaseOrderId`) REFERENCES `purchase_orders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_received_invoice_splits_receivedInvoiceId_lineIndex` ON `received_invoice_splits` (`receivedInvoiceId`, `lineIndex`)",
        "CREATE INDEX IF NOT EXISTS `index_received_invoice_splits_purchaseOrderId` ON `received_invoice_splits` (`purchaseOrderId`)",
        "CREATE TABLE IF NOT EXISTS `stock_items` (`productId` INTEGER NOT NULL, `tracked` INTEGER NOT NULL, `minStock` REAL, `trackedSince` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`productId`), FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE TABLE IF NOT EXISTS `stock_movements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `quantity` REAL NOT NULL, `kind` TEXT NOT NULL, `documentKey` TEXT, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_stock_movements_productId` ON `stock_movements` (`productId`)",
        "CREATE INDEX IF NOT EXISTS `index_stock_movements_documentKey` ON `stock_movements` (`documentKey`)",
        "ALTER TABLE received_invoices ADD COLUMN purchaseOrderId INTEGER"
    )
}
