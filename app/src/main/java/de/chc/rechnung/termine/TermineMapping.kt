package de.chc.rechnung.termine

import de.chc.verbund.KontorTermineContract.Termin
import java.time.LocalDate

/** Kontor's stored [Appointment] ↔ the contract's [Termin] (the Termine app never sees Room types). */
object TermineMapping {
    fun termin(a: Appointment, workers: List<String> = emptyList(), customerName: String = "", place: String = "", linkLabel: String = "") = Termin(
        id = a.id, title = a.title, kind = a.kind, date = a.date.toString(), endDate = a.endDate?.toString(),
        startMinute = a.startMinute, endMinute = a.endMinute, customerId = a.customerId, orderId = a.orderId, offerId = a.offerId,
        projectId = a.projectId, addressMode = a.addressMode, street = a.street, houseNumber = a.houseNumber,
        postalCode = a.postalCode, city = a.city, notes = a.notes, status = a.status, doneAt = a.doneAt?.toString(),
        repeatRule = a.repeatRule, repeatUntil = a.repeatUntil?.toString(), phoneCalendar = a.phoneCalendar,
        phoneCalendarEventId = a.phoneCalendarEventId, reminderMinutes = a.reminderMinutes, workers = workers,
        customerName = customerName, place = place, linkLabel = linkLabel,
    )

    /** [t] as it would be stored; [createdAt] keeps the stored value of an existing appointment. */
    fun appointment(t: Termin, createdAt: Long = System.currentTimeMillis()) = Appointment(
        id = t.id, title = t.title.trim(), kind = t.kind, date = LocalDate.parse(t.date), endDate = t.endDate?.let(LocalDate::parse),
        startMinute = t.startMinute, endMinute = t.endMinute, customerId = t.customerId, orderId = t.orderId, offerId = t.offerId,
        projectId = t.projectId, addressMode = t.addressMode, street = t.street.trim(), houseNumber = t.houseNumber.trim(),
        postalCode = t.postalCode.trim(), city = t.city.trim(), notes = t.notes, status = t.status, doneAt = t.doneAt?.let(LocalDate::parse),
        repeatRule = t.repeatRule, repeatUntil = t.repeatUntil?.let(LocalDate::parse), phoneCalendar = t.phoneCalendar,
        phoneCalendarEventId = t.phoneCalendarEventId, reminderMinutes = t.reminderMinutes, createdAt = createdAt,
    )
}
