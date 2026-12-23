package com.example.retailflow.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object CurrencyFormatter {
    val SUPPORTED_CURRENCIES = listOf("NPR", "USD", "INR")

    fun format(amount: Double, currency: String = "NPR"): String {
        val code = currency.uppercase(Locale.US).ifBlank { "NPR" }
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0 && code != "USD") 0 else 2
            minimumFractionDigits = if (code == "USD" && amount % 1.0 != 0.0) 2 else 0
        }
        return "$code ${nf.format(amount)}"
    }

    fun formatCompact(amount: Double, currency: String = "NPR"): String {
        val code = currency.uppercase(Locale.US).ifBlank { "NPR" }
        return when {
            amount >= 1_000_000 -> "$code ${String.format(Locale.US, "%.1fM", amount / 1_000_000.0)}"
            amount >= 1_000 -> "$code ${String.format(Locale.US, "%.1fk", amount / 1_000.0)}"
            else -> format(amount, code)
        }
    }
}

object DateTimeUtils {
    private fun utcIsoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun localDayFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun shortDayLabelFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE", Locale.US)

    private fun displayTimeFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM d, h:mm a", Locale.US)

    fun nowIso(): String = utcIsoFormat().format(Date())

    fun parseEpochMillis(iso: String): Long? {
        if (iso.isBlank()) return null
        return try {
            utcIsoFormat().parse(iso)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun isToday(iso: String): Boolean {
        val millis = parseEpochMillis(iso) ?: return false
        val today = localDayFormat().format(Date())
        return localDayFormat().format(Date(millis)) == today
    }

    fun dayKey(millis: Long): String = localDayFormat().format(Date(millis))

    fun shortDayLabel(millis: Long): String = shortDayLabelFormat().format(Date(millis))

    fun formatDisplay(iso: String): String {
        val millis = parseEpochMillis(iso) ?: return iso
        return displayTimeFormat().format(Date(millis))
    }

    fun daysAgoMillis(days: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return cal.timeInMillis
    }

    fun generateRetailerId(): String =
        "ret-" + UUID.randomUUID().toString().replace("-", "").take(10)
}
