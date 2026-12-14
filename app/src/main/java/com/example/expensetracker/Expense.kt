package com.example.expensetracker

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID

// Constants
const val BASE_CURRENCY = "USD"
const val KHR_PER_USD = 4_000.0
const val MAX_REMARK_LENGTH = 60

// Expense model
data class Expense(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double,
    val currency: String,
    val category: String,
    val date: LocalDate,
    val remark: String? = null
)

// Convert USD to KHR
fun Expense.amountInKhr(): Double {
    return if (currency == "USD") {
        amount * KHR_PER_USD
    } else {
        amount
    }
}

// Format money
fun formatMoney(amount: Double, currency: String): String {
    return if (currency == "USD") {
        String.format(Locale.US, "$%,.2f", amount)
    } else {
        String.format(Locale.US, "%,.0f ៛", amount)
    }
}

// Format date
// CHANGED: follows the phone's language (English or Khmer), not always US English.
fun formatDate(date: LocalDate): String {
    return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}