package com.sujanix.wallet.ui.components

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val inLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

private val inrFormat: NumberFormat
    get() = NumberFormat.getCurrencyInstance(inLocale).apply {
        currency = java.util.Currency.getInstance("INR")
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

private val inrWholeFormat: NumberFormat
    get() = NumberFormat.getCurrencyInstance(inLocale).apply {
        currency = java.util.Currency.getInstance("INR")
        minimumFractionDigits = 0
        maximumFractionDigits = 0
    }

/** ₹1,23,456.00 (Indian digit grouping). */
fun formatInr(paise: Long): String = inrFormat.format(paise / 100.0).replace(" ", "")

/** ₹1,23,456 — drops paise when they are zero. */
fun formatInrShort(paise: Long): String =
    if (paise % 100 == 0L) inrWholeFormat.format(paise / 100).replace(" ", "") else formatInr(paise)

private val zone: ZoneId get() = ZoneId.systemDefault()

fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))

fun formatDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))

fun formatDateTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a"))

fun isToday(millis: Long): Boolean =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate() == LocalDate.now(zone)

fun dayLabel(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
    }
}

fun updatedLabel(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return "Not synced"
    val minutes = (now - millis) / 60_000
    return when {
        minutes < 1 -> "Updated just now"
        minutes < 60 -> "Updated ${minutes}m ago"
        minutes < 24 * 60 -> "Updated ${minutes / 60}h ago"
        else -> "Updated ${formatDate(millis)}"
    }
}

fun greeting(hour: Int = java.time.LocalTime.now().hour): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** Parses "1,234.50" style user input to paise; null when invalid. */
fun parseRupeesToPaise(input: String): Long? {
    val clean = input.replace(",", "").trim()
    if (clean.isEmpty()) return null
    val value = clean.toBigDecimalOrNull() ?: return null
    if (value.scale() > 2) return null
    return value.movePointRight(2).toLong()
}
