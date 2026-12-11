package com.example.data.util

import com.example.data.model.PhoneFormatInfo

object PhoneNumberParser {

    private data class CountryDialCode(
        val code: String,
        val country: String,
        val minDigits: Int,
        val maxDigits: Int
    )

    private val countryCodes = listOf(
        CountryDialCode("+91", "India", 10, 10),
        CountryDialCode("+1", "United States / Canada", 10, 10),
        CountryDialCode("+44", "United Kingdom", 10, 11),
        CountryDialCode("+971", "United Arab Emirates", 9, 9),
        CountryDialCode("+65", "Singapore", 8, 8),
        CountryDialCode("+61", "Australia", 9, 9),
        CountryDialCode("+49", "Germany", 10, 12),
        CountryDialCode("+33", "France", 9, 9),
        CountryDialCode("+81", "Japan", 10, 10),
        CountryDialCode("+86", "China", 11, 11),
        CountryDialCode("+92", "Pakistan", 10, 10),
        CountryDialCode("+880", "Bangladesh", 10, 10),
        CountryDialCode("+977", "Nepal", 10, 10),
        CountryDialCode("+94", "Sri Lanka", 9, 9),
        CountryDialCode("+966", "Saudi Arabia", 9, 9)
    )

    private val indianShortCodes = setOf(
        "100", "101", "102", "104", "108", "1090", "1091", "1098",
        "112", "139", "14404", "14440", "155260", "181", "1912",
        "1930", "1947", "1950", "1967", "198", "199"
    )

    fun parse(rawInput: String): PhoneFormatInfo {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = "",
                countryName = "Unknown",
                countryCode = "",
                numberType = "Empty input",
                validFormat = false
            )
        }

        val hasPlus = trimmed.startsWith("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = "",
                countryName = "Unknown",
                countryCode = "",
                numberType = "Invalid characters",
                validFormat = false
            )
        }

        // Check Indian short helplines (3 to 6 digits)
        if (!hasPlus && digitsOnly in indianShortCodes) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = digitsOnly,
                countryName = "India",
                countryCode = "+91",
                numberType = "National Helpline / Emergency Shortcode",
                validFormat = true
            )
        }

        // Check Indian toll-free numbers (1800 / 1860)
        if (!hasPlus && (digitsOnly.startsWith("1800") || digitsOnly.startsWith("1860")) &&
            digitsOnly.length in 10..11
        ) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = digitsOnly,
                countryName = "India",
                countryCode = "+91",
                numberType = "Toll-Free / Enterprise Service Number",
                validFormat = true
            )
        }

        // Check explicit international dialing prefix
        val normalizedIntl = when {
            hasPlus -> "+$digitsOnly"
            digitsOnly.startsWith("00") && digitsOnly.length > 5 -> "+${digitsOnly.drop(2)}"
            else -> null
        }

        if (normalizedIntl != null) {
            val matched = countryCodes
                .sortedByDescending { it.code.length }
                .firstOrNull { normalizedIntl.startsWith(it.code) }

            if (matched != null) {
                val subscriber = normalizedIntl.removePrefix(matched.code)
                val valid = subscriber.length in matched.minDigits..matched.maxDigits
                val type = classifySubscriberNumber(matched.code, subscriber)
                return PhoneFormatInfo(
                    rawInput = rawInput,
                    normalizedNumber = normalizedIntl,
                    countryName = matched.country,
                    countryCode = matched.code,
                    numberType = type,
                    validFormat = valid
                )
            }

            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = normalizedIntl,
                countryName = "International",
                countryCode = normalizedIntl.take(4),
                numberType = if (digitsOnly.length in 7..15) "International Number" else "Unusual Length",
                validFormat = digitsOnly.length in 7..15
            )
        }

        // Handle domestic Indian formats (10-digit mobile, 0-prefixed mobile/landline, 91-prefixed 12-digit)
        if (digitsOnly.startsWith("91") && digitsOnly.length == 12) {
            val sub = digitsOnly.drop(2)
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = "+91$sub",
                countryName = "India",
                countryCode = "+91",
                numberType = classifySubscriberNumber("+91", sub),
                validFormat = true
            )
        }

        val domestic = if (digitsOnly.startsWith("0") && digitsOnly.length == 11) {
            digitsOnly.drop(1)
        } else {
            digitsOnly
        }

        if (domestic.length == 10 && domestic.first() in listOf('6', '7', '8', '9')) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = "+91$domestic",
                countryName = "India",
                countryCode = "+91",
                numberType = "Indian Mobile Number (GSM/5G)",
                validFormat = true
            )
        }

        if (domestic.length == 10) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = "+91$domestic",
                countryName = "India",
                countryCode = "+91",
                numberType = "Landline / Fixed-Line (STD)",
                validFormat = true
            )
        }

        if (digitsOnly.length in 3..6) {
            return PhoneFormatInfo(
                rawInput = rawInput,
                normalizedNumber = digitsOnly,
                countryName = "Regional / Shortcode",
                countryCode = "",
                numberType = "Service Shortcode",
                validFormat = true
            )
        }

        return PhoneFormatInfo(
            rawInput = rawInput,
            normalizedNumber = digitsOnly,
            countryName = "Unknown",
            countryCode = "",
            numberType = "Unrecognized Telecom Format",
            validFormat = digitsOnly.length in 7..15
        )
    }

    private fun classifySubscriberNumber(countryCode: String, subscriber: String): String {
        if (countryCode == "+91") {
            if (subscriber.isEmpty()) return "Incomplete Number"
            return when {
                subscriber.startsWith("1800") || subscriber.startsWith("1860") ->
                    "Indian Toll-Free Service Number"
                subscriber.first() in listOf('6', '7', '8', '9') && subscriber.length == 10 ->
                    "Indian Mobile Number"
                subscriber.length == 10 ->
                    "Indian Landline (STD)"
                else -> "Invalid Indian Subscriber Length"
            }
        }
        return "Standard International Subscriber"
    }
}
