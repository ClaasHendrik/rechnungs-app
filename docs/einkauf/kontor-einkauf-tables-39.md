# Einkauf – tables in Kontor's database (schema 39) · draft by Z, 19.12.2026

Rule (M #47, handover B1): Einkauf's data lives in **Kontor's database**; the Einkauf app reads and writes it only
through the Verbund provider (`einkauf.*` methods). No copy in the module. Part D (Lager) is not built; no stock fields.

Already in Kontor (schema 38): contacts with `contactRole`, products with `productUse` + `purchasePriceNet`,
received e-invoices (`received_invoices`, with `sellerTaxId`).

## New tables

| Table | Columns | Notes |
|---|---|---|
| `supplier_details` | `contactId` PK (→ customers.id, cascade), `ourCustomerNumber`, `orderEmail`, `orderPhone`, `minOrderNet` REAL?, `deliveryDays` INT?, `paymentTermsDays` INT?, `notes`, `updatedAt` | One row per supplier contact, optional. The contact itself (name, address, VAT-ID) stays in `customers`. |
| `product_sources` | `id` PK, `productId` (→ products, cascade), `supplierId` (→ customers, cascade), `supplierItemNumber`, `purchasePriceNet` REAL, `packUnit`, `packQuantity` REAL (default 1), `preferred` BOOL, `priceDate` (epoch day), `notes` | Where an article can be bought and for how much. At most one `preferred` per product (enforced in code). `products.purchasePriceNet` = price of the preferred source (kept in step on save). |
| `purchase_orders` | `id` PK, `number` TEXT unique (`B-YYYY-NNN`), `year` INT, `seq` INT, `supplierId` (→ customers, restrict), `orderDate`, `expectedDate`?, `status` (BESTELLT / TEILWEISE_GELIEFERT / GELIEFERT / STORNIERT), `notes`, `createdAt`, `updatedAt` | Number per device: next `seq` = max(seq of year)+1, restarts each year. A cancelled order keeps its number. |
| `purchase_order_lines` | `id` PK, `orderId` (→ purchase_orders, cascade), `position`, `productId`? (→ products, set null), `description`, `quantity` REAL, `unit`, `unitPriceNet` REAL, `taxRate` (TaxRateType), `receivedQuantity` REAL default 0 | Status of the order follows from `receivedQuantity` vs `quantity` (code), unless STORNIERT. |
| `received_invoice_splits` | `id` PK, `receivedInvoiceId` (→ received_invoices, cascade), `lineIndex` INT, `kind` (WARE / BETRIEBSAUSGABE), `purchaseOrderId`? (→ purchase_orders, set null), `suggested` BOOL | Per-line split of a supplier invoice (Part E). Missing row = not yet decided. |

Plus one column: `received_invoices.purchaseOrderId` INTEGER NULL („Zur Bestellung zuordnen“ for the whole invoice).

## Verbund methods (proposal – S drafts `KontorEinkaufContract` with typed objects + round-trip tests)
- read: `einkauf.suppliers` (contacts with isSupplier + details), `einkauf.products` (isBought, with sources),
  `einkauf.orders` (with lines), `einkauf.receivedInvoices` (with splits), `einkauf.nextOrderNumber`
- write: `einkauf.saveSupplier` (contact fields + details; creates the contact with role LIEFERANT or upgrades
  KUNDE → BEIDES), `einkauf.saveSource` / `deleteSource`, `einkauf.saveOrder` (order + lines, number assigned by
  Kontor), `einkauf.setOrderStatus`, `einkauf.receive` (line quantities), `einkauf.assignInvoice`, `einkauf.saveSplits`,
  `einkauf.addReceivedFile` (a file opened in the module goes to Kontor's inbox – same path as Kontor's own import)
- Every write returns the stored object; Kontor validates (numbers, roles) – the module never invents ids or numbers.

Open: whether Belege's free-text „Lieferant“ links to a supplier contact (handover decision 4) – later, Claas.
