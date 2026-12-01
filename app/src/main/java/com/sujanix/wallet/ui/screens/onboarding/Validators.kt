package com.sujanix.wallet.ui.screens.onboarding

import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object Validators {
    private val dobFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val panRegex = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val nameRegex = Regex("^[A-Za-z][A-Za-z .'-]*$")

    fun name(value: String): String? {
        val v = value.trim()
        return when {
            v.isEmpty() -> "Enter your full name"
            v.length < 3 -> "Name looks too short"
            !nameRegex.matches(v) -> "Use letters only, as on your Aadhaar"
            !v.contains(' ') -> "Enter your first and last name"
            else -> null
        }
    }

    fun mobile(value: String): String? = when {
        value.isEmpty() -> "Enter your mobile number"
        value.length != 10 -> "Enter a 10-digit mobile number"
        value.first() !in '6'..'9' -> "Indian mobile numbers start with 6, 7, 8 or 9"
        else -> null
    }

    fun email(value: String): String? =
        if (value.isBlank() || emailRegex.matches(value.trim())) null else "Enter a valid email address"

    fun parseDob(value: String): LocalDate? = runCatching { LocalDate.parse(value, dobFormat) }.getOrNull()

    fun dob(value: String): String? {
        val date = parseDob(value) ?: return "Select your date of birth"
        val age = Period.between(date, LocalDate.now()).years
        return when {
            age < 18 -> "Agents must be at least 18 years old"
            age > 80 -> "Please check the year of birth"
            else -> null
        }
    }

    fun aadhaar(value: String): String? = when {
        value.length != 12 -> "Enter the 12-digit Aadhaar number"
        value.first() == '0' || value.first() == '1' -> "Aadhaar numbers don't start with 0 or 1"
        else -> null
    }

    fun pan(value: String): String? = when {
        value.isEmpty() -> "Enter your PAN"
        !panRegex.matches(value) -> "PAN format is ABCDE1234F"
        else -> null
    }

    fun address(value: String): String? = when {
        value.isBlank() -> "Enter your residential address"
        value.trim().length < 12 -> "Add house number, street and PIN code"
        !Regex("\\b[1-9][0-9]{5}\\b").containsMatchIn(value) -> "Include the 6-digit PIN code"
        else -> null
    }

    /** Returns a reason if the MPIN is too easy to guess. */
    fun weakMpin(pin: String, dob: String?): String? {
        if (pin.length != 4) return null
        val digits = pin.map { it - '0' }
        val allSame = digits.all { it == digits[0] }
        val ascending = digits.zipWithNext().all { (a, b) -> b - a == 1 }
        val descending = digits.zipWithNext().all { (a, b) -> a - b == 1 }
        val year = dob?.let { parseDob(it)?.year?.toString() }
        return when {
            allSame -> "Avoid repeating the same digit"
            ascending || descending -> "Avoid sequences like 1234 or 4321"
            year != null && pin == year -> "Avoid using your birth year"
            pin in setOf("1212", "1122", "6969", "2580", "0852") -> "This MPIN is too common"
            else -> null
        }
    }
}
