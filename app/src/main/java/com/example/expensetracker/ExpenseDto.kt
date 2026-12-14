package com.example.expensetracker

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

// NEW (Lab 6): the expense AS THE SERVER SENDS IT (JSON).
// Your Expense class from Lab 4 stays as it is. This class only exists for the network.
// Why two classes? The server uses a date WITH a time ("2026-07-02T00:00:00Z"),
// but the app only cares about the day (LocalDate). The DTO is the "translator".
//
// TODO (Lab 6): check every field name against the Postman collection.
// If the JSON uses another name, keep the Kotlin name and add @SerialName, e.g.
//     @SerialName("note") val remark: String? = null
@Serializable
data class ExpenseDto(
    val id: String,
    val amount: Double,
    val currency: String,
    val category: String,
    val date: String,              // e.g. "2026-07-02T00:00:00Z"
    val remark: String? = null,    // default -> the app still loads if the server leaves it out
)
// Fields the server sends that are NOT here (like createdBy) are skipped,
// because ApiClient uses Json { ignoreUnknownKeys = true }.

// "2026-07-02T00:00:00Z": always writes the seconds, and "Z" for UTC.
// (OffsetDateTime.toString() would drop ":00" seconds -> "2026-07-02T00:00Z".)
private val API_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

// ---------- Expense -> DTO (when we SEND) ----------

fun Expense.toDto(): ExpenseDto = ExpenseDto(
    id = id,
    amount = amount,
    currency = currency,
    category = category,
    // LocalDate (2026-07-02) -> OffsetDateTime at midnight UTC -> "2026-07-02T00:00:00Z"
    date = date.atStartOfDay().atOffset(ZoneOffset.UTC).format(API_DATE_FORMAT),
    remark = remark,
)

// ---------- DTO -> Expense (when we RECEIVE) ----------

fun ExpenseDto.toExpense(): Expense = Expense(
    id = id,
    amount = amount,
    currency = currency,
    category = category,
    date = parseApiDate(date),
    remark = remark?.takeIf { it.isNotBlank() },
)

// Reads "2026-07-02T00:00:00Z" (or "+07:00", or with milliseconds) and keeps only the day.
// Falls back to "2026-07-02T00:00:00" and "2026-07-02", in case a record was saved differently.
private fun parseApiDate(text: String): LocalDate =
    try {
        OffsetDateTime.parse(text).toLocalDate()
    } catch (e: DateTimeParseException) {
        try {
            LocalDateTime.parse(text).toLocalDate()
        } catch (e: DateTimeParseException) {
            LocalDate.parse(text.take(10))
        }
    }
