package com.example.data.util

import com.example.data.model.ModerationCheckResult

object PrivacySanitizer {

    private val otpRegex = Regex("""\b(?:otp|pin|cvv|code|passcode)\s*[:\-]?\s*(\d{4,8})\b""", RegexOption.IGNORE_CASE)
    private val cardRegex = Regex("""\b(?:\d[ -]?){13,16}\b""")
    private val aadhaarRegex = Regex("""\b\d{4}[\s-]?\d{4}[\s-]?\d{4}\b""")
    private val panRegex = Regex("""\b[A-Z]{5}\d{4}[A-Z]\b""")
    private val emailRegex = Regex("""\b[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}\b""")
    private val phoneLeakRegex = Regex("""(?:\+?\d[\d\s\-]{8,14}\d)""")
    private val urlRegex = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)

    private val abusiveWords = setOf(
        "bastard", "idiot", "moron", "bitch", "fuck", "shit", "asshole", "scumbag", "retard"
    )

    /**
     * Masks sensitive credentials (OTPs, CVVs, PAN, Aadhaar, payment cards) before optional local/private history storage.
     */
    fun redactSensitiveTokensForHistory(input: String): String {
        var sanitized = input.trim()
        sanitized = otpRegex.replace(sanitized) { match ->
            val prefix = match.value.substringBefore(match.groupValues[1])
            "${prefix}[REDACTED_CODE]"
        }
        sanitized = cardRegex.replace(sanitized, "[REDACTED_CARD]")
        sanitized = aadhaarRegex.replace(sanitized, "[REDACTED_ID]")
        sanitized = panRegex.replace(sanitized, "[REDACTED_PAN]")
        return sanitized.take(1900)
    }

    /**
     * Enforces community moderation rules against PII leaks, spam links, gibberish, and abuse.
     */
    fun moderateCommunityComment(comment: String): ModerationCheckResult {
        val trimmed = comment.trim()
        if (trimmed.length < 10) {
            return ModerationCheckResult(false, "Please write at least 10 characters describing your experience.")
        }
        if (trimmed.length > 500) {
            return ModerationCheckResult(false, "Comment must be 500 characters or fewer.")
        }
        if (emailRegex.containsMatchIn(trimmed)) {
            return ModerationCheckResult(false, "Moderation blocked: Do not share personal email addresses.")
        }
        if (aadhaarRegex.containsMatchIn(trimmed) || panRegex.containsMatchIn(trimmed) || cardRegex.containsMatchIn(trimmed)) {
            return ModerationCheckResult(false, "Moderation blocked: Never include Aadhaar, PAN, or card numbers.")
        }
        if (phoneLeakRegex.containsMatchIn(trimmed)) {
            return ModerationCheckResult(false, "Moderation blocked: Do not post private third-party phone numbers inside comments.")
        }
        if (urlRegex.containsMatchIn(trimmed)) {
            return ModerationCheckResult(false, "Moderation blocked: External links are not permitted in community comments to prevent spam.")
        }
        val lower = trimmed.lowercase()
        if (abusiveWords.any { word -> Regex("""\b$word\b""").containsMatchIn(lower) }) {
            return ModerationCheckResult(false, "Moderation blocked: Please keep reports respectful and free of abusive language.")
        }
        val repeatedCharRegex = Regex("""(.)\1{6,}""")
        if (repeatedCharRegex.containsMatchIn(trimmed)) {
            return ModerationCheckResult(false, "Moderation blocked: Repeated spam characters detected.")
        }
        val uniqueWords = trimmed.split(Regex("""\s+""")).filter { it.length >= 2 }.toSet()
        if (uniqueWords.size < 3) {
            return ModerationCheckResult(false, "Please provide specific, helpful details about the call.")
        }
        return ModerationCheckResult(true)
    }

    fun buildSafeAlias(displayName: String?, uid: String): String {
        val clean = displayName
            ?.trim()
            ?.substringBefore("@")
            ?.replace(Regex("[^a-zA-Z0-9 ]"), "")
            ?.trim()
            .orEmpty()
        return if (clean.length >= 2) {
            clean.take(24)
        } else {
            "ShieldUser_${uid.takeLast(4).ifEmpty { "0000" }}"
        }
    }
}
