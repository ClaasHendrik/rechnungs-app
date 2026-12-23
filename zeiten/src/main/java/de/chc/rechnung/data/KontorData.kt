package de.chc.rechnung.data

import android.content.Context
import android.os.Bundle
import de.chc.verbund.KontorClient
import de.chc.verbund.KontorConnection
import de.chc.verbund.StrictReadsKey
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/**
 * Kontor's data for the Zeiten app, read over the Verbund ([C]). Same method names as Kontor's DAOs, so the shared
 * Zeiten code is unchanged. Without Kontor (or with a Kontor that does not answer) every read is empty / null:
 * the Zeiten app keeps working on its own projects and hours.
 */
class KontorData(private val context: Context) {
    companion object {
        /** Test hook (Robolectric has no second app): one call into Kontor, null if Kontor is missing or refuses. */
        @Volatile var call: (Context, String, String?, Bundle?) -> Bundle? = { ctx, method, arg, extras ->
            KontorClient.kontorPackage(ctx)?.let { Verbund.call(ctx, it, method, arg, extras) }
        }
    }

    private suspend fun json(method: String, arg: String? = null): String? = withContext(Dispatchers.IO) {
        val answer = runCatching { C.json(call(context, method, arg, null)) }.getOrNull()
        if (answer == null) unanswered()
        answer
    }

    /** 770: no answer is not „nothing there“: said on screen, and a save or delete stops. */
    private suspend fun unanswered() {
        if (kotlin.coroutines.coroutineContext[StrictReadsKey] != null) throw de.chc.rechnung.zeiten.Zeiten.Locked(C.NO_KONTOR)
        KontorConnection.reportFailedRead()
    }

    private class NoPage : Exception()

    /** A long list in pages ([VerbundPaging]). A page without an answer fails the whole read: never a part as if all. */
    private suspend fun <T> paged(method: String, decode: (String?) -> List<T>): List<T> = withContext(Dispatchers.IO) {
        try {
            VerbundPaging.all(VerbundPaging.ROWS) { extras ->
                val b = runCatching { call(context, method, null, extras) }.getOrNull() ?: throw NoPage()
                val json = C.json(b)?.takeIf { runCatching { org.json.JSONArray(it) }.isSuccess } ?: throw NoPage()
                decode(json) to VerbundPaging.next(b)
            }
        } catch (e: NoPage) { unanswered(); emptyList() }
    }

    private fun dateOrNull(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun date(s: String?): LocalDate = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    private fun tax(s: String) = TaxRateType.entries.firstOrNull { it.name == s } ?: TaxRateType.STANDARD
    private fun <T> live(load: suspend () -> T): Flow<T> = KontorConnection.retries.map { load() }.flowOn(Dispatchers.IO)

    val customers = Customers()
    val products = Products()
    val offers = Offers()
    val orders = Orders()
    val invoices = Invoices()
    val templates = Templates()

    inner class Customers {
        suspend fun getAll(): List<Customer> = paged(C.CUSTOMERS, C::customers).map { Customer(it.id, it.name, it.city, it.number.ifBlank { null }, it.draft, it.street, it.houseNumber, it.postalCode) }
        suspend fun getById(id: Long): Customer? = getAll().firstOrNull { it.id == id }
        fun observeAll(): Flow<List<Customer>> = live { getAll() }
    }

    inner class Products {
        /** Only the hourly items (the contract sends no others): what the entry form offers as rates. */
        suspend fun getAll(): List<Product> = C.products(json(C.PRODUCTS_HOURLY)).map {
            Product(it.id, it.name, it.unit, it.priceNet.toDoubleOrNull() ?: 0.0, tax(it.taxRate))
        }
        fun observeAll(): Flow<List<Product>> = live { getAll() }
    }

    private fun offer(d: C.Doc) = Offer(
        id = d.id, customerId = d.customerId ?: 0, offerDate = date(d.date), notes = d.notes,
        deliveryAddressEnabled = d.deliveryAddressEnabled, deliveryStreet = d.deliveryStreet, deliveryHouseNumber = d.deliveryHouseNumber,
        deliveryPostalCode = d.deliveryPostalCode, deliveryCity = d.deliveryCity, offerNumber = d.number.ifBlank { null },
        invoiceId = d.invoiceId, validUntil = dateOrNull(d.validUntil) ?: LocalDate.now().plusDays(30),
        acceptedAt = dateOrNull(d.acceptedAt), rejectedAt = dateOrNull(d.rejectedAt),
    )

    inner class Offers {
        suspend fun getAll(): List<Offer> = paged(C.OFFERS, C::docs).map(::offer)
        suspend fun getById(id: Long): Offer? = getWithLineItems(id)?.offer
        suspend fun getWithLineItems(id: Long): OfferWithLineItems? = C.doc(json(C.OFFERS, id.toString()))?.let { d ->
            OfferWithLineItems(offer(d), d.lines.map {
                OfferLineItem(offerId = d.id, position = it.position, description = it.description, quantity = it.quantity.toDoubleOrNull() ?: 0.0,
                    unit = it.unit, unitPriceNet = it.unitPriceNet.toDoubleOrNull() ?: 0.0, taxRateType = tax(it.taxRate), sourceProductId = it.sourceProductId)
            })
        }
        fun observeAll(): Flow<List<Offer>> = live { getAll() }
    }

    private fun order(d: C.Doc) = Order(
        id = d.id, customerId = d.customerId ?: 0, orderDate = date(d.date), notes = d.notes,
        deliveryAddressEnabled = d.deliveryAddressEnabled, deliveryStreet = d.deliveryStreet, deliveryHouseNumber = d.deliveryHouseNumber,
        deliveryPostalCode = d.deliveryPostalCode, deliveryCity = d.deliveryCity, invoiceId = d.invoiceId,
        deliveryNoteNumber = d.number.ifBlank { null }, statusName = d.status,
        bestaetigtAt = dateOrNull(d.confirmedAt), geliefertAt = dateOrNull(d.deliveredAt),
    )

    inner class Orders {
        // Kontor's order (date, then id, newest first): pages come by id.
        suspend fun getAll(): List<Order> = paged(C.ORDERS, C::docs).sortedWith(compareByDescending<C.Doc> { it.date }.thenByDescending { it.id }).map(::order)
        suspend fun getById(id: Long): Order? = getWithLineItems(id)?.order
        suspend fun getWithLineItems(id: Long): OrderWithLineItems? = C.doc(json(C.ORDERS, id.toString()))?.let { d ->
            OrderWithLineItems(order(d), d.lines.map {
                OrderLineItem(orderId = d.id, position = it.position, description = it.description, quantity = it.quantity.toDoubleOrNull() ?: 0.0,
                    unit = it.unit, unitPriceNet = it.unitPriceNet.toDoubleOrNull() ?: 0.0, taxRateType = tax(it.taxRate), sourceProductId = it.sourceProductId)
            })
        }
        fun observeAll(): Flow<List<Order>> = live { getAll() }
    }

    inner class Invoices {
        suspend fun getAll(): List<Invoice> = paged(C.INVOICES, C::invoices).map {
            Invoice(it.id, it.number.ifBlank { null }, it.customerId ?: 0, date(it.date), InvoiceStatus.entries.firstOrNull { s -> s.name == it.status } ?: InvoiceStatus.DRAFT)
        }
        suspend fun getById(id: Long): Invoice? = getAll().firstOrNull { it.id == id }
        fun observeAll(): Flow<List<Invoice>> = live { getAll() }
    }

    inner class Templates {
        /** Kontor chooses its default Vordruck when the request says 0. */
        suspend fun getDefault(): InvoiceTemplate = InvoiceTemplate(0)
    }
}
