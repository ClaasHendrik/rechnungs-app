package de.chc.rechnung.data

import androidx.room.TypeConverter
import java.time.LocalDate

class Converters {

    @TypeConverter
    fun fromEpochDay(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }

    @TypeConverter
    fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun fromTaxRateType(value: TaxRateType): String = value.name

    @TypeConverter
    fun toTaxRateType(value: String): TaxRateType = TaxRateType.valueOf(value)

    @TypeConverter
    fun fromCustomerTaxStatus(value: CustomerTaxStatus): String = value.name

    @TypeConverter
    fun toCustomerTaxStatus(value: String): CustomerTaxStatus = CustomerTaxStatus.valueOf(value)

    @TypeConverter
    fun fromTemplateMode(value: TemplateMode): String = value.name

    @TypeConverter
    fun toTemplateMode(value: String): TemplateMode = TemplateMode.valueOf(value)

    @TypeConverter
    fun fromInvoiceStatus(value: InvoiceStatus): String = value.name

    @TypeConverter
    fun toInvoiceStatus(value: String): InvoiceStatus = InvoiceStatus.valueOf(value)

    @TypeConverter
    fun fromPaymentType(value: PaymentType): String = value.name

    @TypeConverter
    fun toPaymentType(value: String): PaymentType = PaymentType.valueOf(value)

    @TypeConverter
    fun fromPaymentTerms(value: PaymentTerms): String = value.name

    @TypeConverter
    fun toPaymentTerms(value: String): PaymentTerms = PaymentTerms.parse(value)

    @TypeConverter
    fun fromInstallmentInterval(value: InstallmentInterval): String = value.name

    @TypeConverter
    fun toInstallmentInterval(value: String): InstallmentInterval = InstallmentInterval.valueOf(value)

    @TypeConverter
    fun fromCategoryValueType(value: CategoryValueType): String = value.name

    @TypeConverter
    fun toCategoryValueType(value: String): CategoryValueType = CategoryValueType.valueOf(value)

    @TypeConverter
    fun fromUnitType(value: UnitType): String = value.name

    @TypeConverter
    fun toUnitType(value: String): UnitType = UnitType.valueOf(value)
}
