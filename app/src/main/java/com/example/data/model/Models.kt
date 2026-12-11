package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val saveHistoryConsent: Boolean = true,
    val totalScans: Long = 0L,
    val reportsSubmitted: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScanHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryType: String = "MESSAGE_SCAN",
    val queryText: String = "",
    val riskScore: Long = 0L,
    val verdict: String = "INSUFFICIENT_INFORMATION",
    val category: String = "",
    val summary: String = "",
    val phoneNumberNormalized: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ReportCategory(val label: String) {
    GOV_IMPERSONATION("Gov Impersonation"),
    BANK_FRAUD("Bank / UPI Fraud"),
    OTP_SCAM("OTP / KYC Scam"),
    SPAM_TELEMARKETER("Spam / Telemarketer"),
    DELIVERY_SCAM("Delivery / Courier Scam"),
    LEGITIMATE_BUSINESS("Legitimate Business"),
    OFFICIAL_HELPLINE("Official Helpline"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ReportCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class CommunityPhoneReport(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorAlias: String = "",
    val normalizedNumber: String = "",
    val countryName: String = "",
    val category: String = ReportCategory.OTHER.name,
    val scamReport: Boolean = true,
    val rating: Long = 1L,
    val comment: String = "",
    val helpfulCount: Long = 0L,
    val unhelpfulCount: Long = 0L,
    val moderationStatus: String = "APPROVED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportVote(
    @DocumentId val id: String = "",
    val voterId: String = "",
    val voteType: String = "HELPFUL",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class MessageRiskLevel(val label: String) {
    SAFE("SAFE"),
    SUSPICIOUS("SUSPICIOUS"),
    HIGH_RISK("HIGH RISK");

    companion object {
        fun fromScore(score: Int): MessageRiskLevel = when {
            score >= 65 -> HIGH_RISK
            score >= 30 -> SUSPICIOUS
            else -> SAFE
        }

        fun fromRaw(raw: String, score: Int): MessageRiskLevel = when (raw.uppercase().trim()) {
            "SAFE" -> SAFE
            "SUSPICIOUS" -> SUSPICIOUS
            "HIGH_RISK", "HIGH RISK", "DANGEROUS" -> HIGH_RISK
            else -> fromScore(score)
        }
    }
}

data class SuspiciousIndicator(
    val snippet: String,
    val category: String,
    val reason: String
)

data class MessageScanResult(
    val riskScore: Int,
    val riskLevel: MessageRiskLevel,
    val scamType: String,
    val explanation: String,
    val suspiciousIndicators: List<SuspiciousIndicator>,
    val recommendedActions: List<String>,
    val confidenceNote: String
)

enum class PhoneClassification(val label: String) {
    OFFICIALLY_VERIFIED("Officially Verified"),
    COMMUNITY_REPORTED("Community Reported"),
    POTENTIALLY_SUSPICIOUS("Potentially Suspicious"),
    INSUFFICIENT_INFORMATION("Insufficient Information");

    companion object {
        fun fromRaw(raw: String): PhoneClassification = when (raw.uppercase().trim()) {
            "OFFICIALLY_VERIFIED", "OFFICIALLY VERIFIED" -> OFFICIALLY_VERIFIED
            "COMMUNITY_REPORTED", "COMMUNITY REPORTED" -> COMMUNITY_REPORTED
            "POTENTIALLY_SUSPICIOUS", "POTENTIALLY SUSPICIOUS" -> POTENTIALLY_SUSPICIOUS
            else -> INSUFFICIENT_INFORMATION
        }
    }
}

enum class CallerEntityType(val label: String) {
    GOVERNMENT_DEPARTMENT("Government Department"),
    POLICE_DEPARTMENT("Police Department"),
    BANK("Bank / Financial Institution"),
    GOVERNMENT_HELPLINE("Government Helpline"),
    PRIVATE_BUSINESS("Private Business"),
    UNKNOWN_CALLER("Unknown Caller");

    companion object {
        fun fromRaw(raw: String): CallerEntityType = when (raw.uppercase().trim()) {
            "GOVERNMENT_DEPARTMENT", "GOVERNMENT DEPARTMENT" -> GOVERNMENT_DEPARTMENT
            "POLICE_DEPARTMENT", "POLICE DEPARTMENT", "POLICE" -> POLICE_DEPARTMENT
            "BANK", "BANK / FINANCIAL INSTITUTION" -> BANK
            "GOVERNMENT_HELPLINE", "GOVERNMENT HELPLINE", "HELPLINE" -> GOVERNMENT_HELPLINE
            "PRIVATE_BUSINESS", "PRIVATE BUSINESS", "BUSINESS" -> PRIVATE_BUSINESS
            else -> UNKNOWN_CALLER
        }
    }
}

data class VerifiedSource(
    val title: String,
    val url: String,
    val isOfficialGovDomain: Boolean
)

data class PhoneFormatInfo(
    val rawInput: String,
    val normalizedNumber: String,
    val countryName: String,
    val countryCode: String,
    val numberType: String,
    val validFormat: Boolean
)

data class PhoneVerificationResult(
    val formatInfo: PhoneFormatInfo,
    val classification: PhoneClassification,
    val confidenceLevel: String,
    val entityType: CallerEntityType,
    val associatedEntityName: String?,
    val summary: String,
    val aiAssessmentNote: String,
    val verifiedSources: List<VerifiedSource>,
    val searchQueriesUsed: List<String>,
    val notEnoughVerifiedInfo: Boolean
)

data class GovernmentContactResult(
    val id: String,
    val departmentName: String,
    val phoneNumber: String,
    val stateOrJurisdiction: String,
    val category: String,
    val sourceWebsite: String,
    val sourceDomain: String,
    val verificationDate: String,
    val officialGovDomain: Boolean,
    val confidenceNote: String
)

data class ModerationCheckResult(
    val allowed: Boolean,
    val reason: String? = null
)

data class CommunityNumberStats(
    val totalReports: Int,
    val scamReportCount: Int,
    val trustScore: Int
)
