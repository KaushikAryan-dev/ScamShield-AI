package com.example.data.repository

import android.util.Log
import com.example.data.model.CallerEntityType
import com.example.data.model.GovernmentContactResult
import com.example.data.model.MessageRiskLevel
import com.example.data.model.MessageScanResult
import com.example.data.model.PhoneClassification
import com.example.data.model.PhoneFormatInfo
import com.example.data.model.PhoneVerificationResult
import com.example.data.model.SuspiciousIndicator
import com.example.data.model.VerifiedSource
import com.example.data.util.OfficialGovDirectory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GroundingMetadata
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

private const val TAG = "GeminiScamRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiScamRepository {

    private val messageAnalysisSchema = Schema.obj(
        properties = mapOf(
            "riskScore" to Schema.integer(description = "Risk score from 0 (completely benign) to 100 (confirmed scam patterns)"),
            "riskLevel" to Schema.enumeration(
                values = listOf("SAFE", "SUSPICIOUS", "HIGH_RISK"),
                description = "Overall message risk tier"
            ),
            "scamType" to Schema.string(description = "Primary scam pattern detected or Benign Message"),
            "explanation" to Schema.string(description = "Clear explanation of why the message is dangerous or safe"),
            "suspiciousIndicators" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "snippet" to Schema.string(description = "Exact suspicious word, URL, or request from the message"),
                        "category" to Schema.string(description = "Indicator type e.g. Phishing Link, OTP Request, Urgency, Impersonation"),
                        "reason" to Schema.string(description = "Why this element is risky")
                    )
                ),
                description = "List of highlighted suspicious words, links, or requests"
            ),
            "recommendedActions" to Schema.array(
                items = Schema.string(),
                description = "Actionable next steps for the user"
            ),
            "confidenceNote" to Schema.string(description = "AI prediction caveat noting analysis is pattern-based")
        )
    )

    private val messageSystemInstruction = content {
        text(
            """
            You are ScamShield AI, an expert cybersecurity and anti-fraud analyst.
            Analyze pasted SMS, WhatsApp, email, or chat messages for phishing, fake UPI/payment links,
            OTP/PIN/CVV scams, lottery/job scams, digital arrest threats, bank/government impersonation,
            shortened or lookalike URLs, and urgency tactics.
            Rules:
            1. Assign a calibrated riskScore (0-100): 0-29 SAFE, 30-64 SUSPICIOUS, 65-100 HIGH_RISK.
            2. Highlight exact suspicious words, URLs, or requests present in the text.
            3. Never repeat or leak any raw OTPs, PINs, or card numbers in recommendations.
            4. Clearly distinguish AI pattern assessment from confirmed facts.
            """.trimIndent()
        )
    }

    private fun createMessageModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = messageAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = messageSystemInstruction
        )

    private val primaryMessageModel by lazy {
        createMessageModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackMessageModel by lazy {
        createMessageModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val groundedLookupSystemInstruction = content {
        text(
            """
            You are ScamShield AI's phone verification and official directory research analyst.
            You MUST use Google Search to look up publicly available, authoritative records for phone numbers
            and government departments (prioritizing .gov.in, .nic.in, police, RBI, banks, railways, and official portals).
            STRICT ACCURACY & ANTI-FABRICATION RULES:
            - NEVER invent or fabricate phone numbers, government affiliations, URLs, or search results.
            - NEVER classify a number as OFFICIALLY_VERIFIED unless backed by a verifiable official website or directory found via search.
            - NEVER claim a number is safe simply because no scam reports exist.
            - If reliable public information cannot be found, set classification to INSUFFICIENT_INFORMATION and notEnoughVerifiedInfo to true.
            Respond strictly with a single JSON object (no markdown fences) with keys:
            {
              "classification": "OFFICIALLY_VERIFIED" | "COMMUNITY_REPORTED" | "POTENTIALLY_SUSPICIOUS" | "INSUFFICIENT_INFORMATION",
              "confidenceLevel": "High" | "Medium" | "Low",
              "entityType": "GOVERNMENT_DEPARTMENT" | "POLICE_DEPARTMENT" | "BANK" | "GOVERNMENT_HELPLINE" | "PRIVATE_BUSINESS" | "UNKNOWN_CALLER",
              "associatedEntityName": string or null,
              "summary": string,
              "aiAssessmentNote": string,
              "notEnoughVerifiedInfo": boolean
            }
            """.trimIndent()
        )
    }

    private fun createGroundedModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = groundedLookupSystemInstruction
        )

    private val primaryGroundedModel by lazy {
        createGroundedModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackGroundedModel by lazy {
        createGroundedModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val govSearchSystemInstruction = content {
        text(
            """
            You are ScamShield AI's Government Official Number Finder (focusing on India central and state departments:
            police, cybercrime, electricity boards, public-sector banks, Indian Railways, UIDAI, tax, consumer helplines).
            Use Google Search prioritizing site:gov.in, site:nic.in, and official statutory domains (e.g., rbi.org.in).
            STRICT ACCURACY RULES:
            - NEVER fabricate a government phone number or source website.
            - Include only contacts directly supported by official search results.
            - If no official contact is verified, return an empty contacts array.
            Respond strictly with a single JSON object (no markdown fences):
            {
              "contacts": [
                {
                  "departmentName": string,
                  "phoneNumber": string,
                  "stateOrJurisdiction": string,
                  "category": string,
                  "sourceWebsite": string,
                  "confidenceNote": string
                }
              ]
            }
            """.trimIndent()
        )
    }

    private fun createGovSearchModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = govSearchSystemInstruction
        )

    private val primaryGovModel by lazy {
        createGovSearchModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackGovModel by lazy {
        createGovSearchModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeMessage(
        messageText: String,
        onPartialProgress: (Int) -> Unit = {}
    ): MessageScanResult {
        val prompt = """
            Analyze the following suspicious message for scam indicators, phishing, financial fraud, impersonation, or OTP theft:
            ---
            ${messageText.trim().take(4000)}
            ---
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryMessageModel,
            fallback = fallbackMessageModel
        ) { model ->
            val buffer = StringBuilder()
            var chunkCount = 0
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    chunkCount++
                    onPartialProgress((chunkCount * 10).coerceAtMost(90))
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty analysis response.")
        }

        val json = JSONObject(jsonString)
        val riskScore = json.optInt("riskScore", 50).coerceIn(0, 100)
        val riskLevel = MessageRiskLevel.fromRaw(json.optString("riskLevel", ""), riskScore)
        val scamType = json.optString("scamType", "Unclassified Message")
        val explanation = json.optString("explanation", "Analysis completed.")
        val confidenceNote = json.optString(
            "confidenceNote",
            "AI pattern assessment — verify independently before taking action."
        )

        val indicatorsArray = json.optJSONArray("suspiciousIndicators") ?: JSONArray()
        val indicators = (0 until indicatorsArray.length()).mapNotNull { idx ->
            val item = indicatorsArray.optJSONObject(idx) ?: return@mapNotNull null
            val snippet = item.optString("snippet").trim()
            if (snippet.isEmpty()) return@mapNotNull null
            SuspiciousIndicator(
                snippet = snippet,
                category = item.optString("category", "Indicator"),
                reason = item.optString("reason", "")
            )
        }

        val actionsArray = json.optJSONArray("recommendedActions") ?: JSONArray()
        val actions = (0 until actionsArray.length()).mapNotNull { idx ->
            actionsArray.optString(idx).trim().takeIf { it.isNotEmpty() }
        }.ifEmpty {
            listOf(
                "Do not click unverified links or share OTPs, PINs, or passwords.",
                "Verify directly using official organization websites or helplines."
            )
        }

        return MessageScanResult(
            riskScore = riskScore,
            riskLevel = riskLevel,
            scamType = scamType,
            explanation = explanation,
            suspiciousIndicators = indicators,
            recommendedActions = actions,
            confidenceNote = confidenceNote
        )
    }

    suspend fun verifyPhoneNumber(
        formatInfo: PhoneFormatInfo,
        communityReportCount: Int,
        communityScamCount: Int
    ): PhoneVerificationResult {
        val lookupNumber = formatInfo.normalizedNumber.ifBlank { formatInfo.rawInput.trim() }

        // Check authoritative baseline directory first for exact Indian official codes
        val exactGovMatch = OfficialGovDirectory.matchExactNumber(lookupNumber)

        val prompt = """
            Research publicly available information via Google Search for phone number: "$lookupNumber"
            Detected country: ${formatInfo.countryName} (${formatInfo.countryCode}), format: ${formatInfo.numberType}.
            Check official government portals (.gov.in, .nic.in), police/cybercrime pages, verified bank websites, or scam alert advisories.
            Current community reports in app: $communityReportCount total ($communityScamCount flagged suspicious).
            Remember: NEVER mark OFFICIALLY_VERIFIED unless confirmed on an authoritative source. If no reliable public evidence exists, return INSUFFICIENT_INFORMATION and notEnoughVerifiedInfo = true.
        """.trimIndent()

        var groundingMetadata: GroundingMetadata? = null
        val rawText = runWithFallback(
            primary = primaryGroundedModel,
            fallback = fallbackGroundedModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                if (!chunk.text.isNullOrEmpty()) {
                    buffer.append(chunk.text)
                }
                val chunkGrounding = chunk.candidates.firstOrNull()?.groundingMetadata
                if (chunkGrounding != null) {
                    groundingMetadata = chunkGrounding
                }
            }
            buffer.toString()
        }

        val groundingSources = extractVerifiedSources(groundingMetadata)
        val searchQueries = groundingMetadata?.webSearchQueries.orEmpty()

        val parsed = extractJsonObjectSafely(rawText)
        val rawClassification = parsed?.optString("classification", "INSUFFICIENT_INFORMATION")
            ?: "INSUFFICIENT_INFORMATION"
        var classification = PhoneClassification.fromRaw(rawClassification)
        var entityType = CallerEntityType.fromRaw(parsed?.optString("entityType", "UNKNOWN_CALLER") ?: "UNKNOWN_CALLER")
        var entityName = parsed?.optString("associatedEntityName")
            ?.takeIf { it.isNotBlank() && it != "null" }
        var summary = parsed?.optString("summary")?.takeIf { it.isNotBlank() }
            ?: "No verified public records confirmed for $lookupNumber."
        var aiNote = parsed?.optString("aiAssessmentNote")?.takeIf { it.isNotBlank() }
            ?: "AI assessment based on available public search grounding and community signals."
        var confidence = parsed?.optString("confidenceLevel")?.takeIf { it.isNotBlank() } ?: "Low"
        var notEnoughInfo = parsed?.optBoolean("notEnoughVerifiedInfo", true) ?: true

        val combinedSources = mutableListOf<VerifiedSource>()
        if (exactGovMatch != null) {
            combinedSources.add(
                VerifiedSource(
                    title = "${exactGovMatch.departmentName} (Official Directory)",
                    url = exactGovMatch.sourceWebsite,
                    isOfficialGovDomain = exactGovMatch.officialGovDomain
                )
            )
            classification = PhoneClassification.OFFICIALLY_VERIFIED
            entityType = when {
                exactGovMatch.category.contains("Police", ignoreCase = true) -> CallerEntityType.POLICE_DEPARTMENT
                exactGovMatch.category.contains("Banking", ignoreCase = true) -> CallerEntityType.BANK
                else -> CallerEntityType.GOVERNMENT_HELPLINE
            }
            entityName = exactGovMatch.departmentName
            summary = exactGovMatch.confidenceNote
            confidence = "High"
            notEnoughInfo = false
        }
        groundingSources.forEach { src ->
            if (combinedSources.none { it.url == src.url }) {
                combinedSources.add(src)
            }
        }

        // Strict accuracy enforcement:
        // Never allow OFFICIALLY_VERIFIED without an actual authoritative source URL
        if (classification == PhoneClassification.OFFICIALLY_VERIFIED && combinedSources.isEmpty()) {
            classification = PhoneClassification.INSUFFICIENT_INFORMATION
            confidence = "Low"
            notEnoughInfo = true
        }

        // Distinguish community reports from official verification; never claim "safe" just because reports == 0
        if (combinedSources.isEmpty() && exactGovMatch == null) {
            if (communityScamCount > 0) {
                classification = if (communityScamCount >= 2) {
                    PhoneClassification.POTENTIALLY_SUSPICIOUS
                } else {
                    PhoneClassification.COMMUNITY_REPORTED
                }
                confidence = "Medium (Community Reports)"
                notEnoughInfo = false
                summary = "No official directory listing found, but $communityScamCount user report(s) flagged suspicious activity."
            } else if (communityReportCount > 0) {
                classification = PhoneClassification.COMMUNITY_REPORTED
                confidence = "Low (Community Reports)"
                notEnoughInfo = false
            } else {
                classification = PhoneClassification.INSUFFICIENT_INFORMATION
                confidence = "Low"
                notEnoughInfo = true
                summary = "Not Enough Verified Information. Absence of scam reports does not guarantee this number is safe."
            }
        }

        return PhoneVerificationResult(
            formatInfo = formatInfo,
            classification = classification,
            confidenceLevel = confidence,
            entityType = entityType,
            associatedEntityName = entityName,
            summary = summary,
            aiAssessmentNote = aiNote,
            verifiedSources = combinedSources,
            searchQueriesUsed = searchQueries,
            notEnoughVerifiedInfo = notEnoughInfo
        )
    }

    suspend fun searchOfficialGovernmentNumbers(
        query: String,
        stateFilter: String
    ): Pair<List<GovernmentContactResult>, List<VerifiedSource>> {
        val localMatches = OfficialGovDirectory.filterLocal(query, stateFilter)
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank() && (stateFilter.isBlank() || stateFilter == "All India")) {
            return localMatches to emptyList()
        }

        val stateClause = if (stateFilter.isNotBlank() && stateFilter != "All India") {
            "in $stateFilter, India"
        } else {
            "in India (central or state government)"
        }
        val prompt = """
            Find official government contact numbers for "$trimmedQuery" $stateClause.
            Prioritize site:gov.in, site:nic.in, police portals, cybercrime, electricity boards, public-sector banks, and railways.
            Only include numbers directly confirmed in search results with their exact source URL.
        """.trimIndent()

        var groundingMetadata: GroundingMetadata? = null
        val rawText = runWithFallback(
            primary = primaryGovModel,
            fallback = fallbackGovModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                if (!chunk.text.isNullOrEmpty()) {
                    buffer.append(chunk.text)
                }
                val chunkGrounding = chunk.candidates.firstOrNull()?.groundingMetadata
                if (chunkGrounding != null) {
                    groundingMetadata = chunkGrounding
                }
            }
            buffer.toString()
        }

        val groundingSources = extractVerifiedSources(groundingMetadata)
        val parsed = extractJsonObjectSafely(rawText)
        val contactsArray = parsed?.optJSONArray("contacts") ?: JSONArray()

        val groundedResults = (0 until contactsArray.length()).mapNotNull { idx ->
            val item = contactsArray.optJSONObject(idx) ?: return@mapNotNull null
            val dept = item.optString("departmentName").trim()
            val phone = item.optString("phoneNumber").trim()
            val sourceUrl = item.optString("sourceWebsite").trim()
            if (dept.isEmpty() || phone.isEmpty() || sourceUrl.isEmpty()) return@mapNotNull null

            val domain = extractDomain(sourceUrl)
            val isGovDomain = isAuthoritativeGovDomain(domain)
            // Enforce: never present an unverified AI number unless backed by grounding URLs or authoritative domain
            val urlCorroborated = groundingSources.any {
                it.url.equals(sourceUrl, ignoreCase = true) || extractDomain(it.url) == domain
            }
            if (!urlCorroborated && !isGovDomain) return@mapNotNull null

            GovernmentContactResult(
                id = "ai_${dept.hashCode()}_${phone.hashCode()}",
                departmentName = dept,
                phoneNumber = phone,
                stateOrJurisdiction = item.optString("stateOrJurisdiction", stateFilter.ifBlank { "India" }),
                category = item.optString("category", "Government Service"),
                sourceWebsite = sourceUrl,
                sourceDomain = domain,
                verificationDate = "2026-12-11",
                officialGovDomain = isGovDomain,
                confidenceNote = item.optString("confidenceNote", "Verified via Google Search grounding.")
            )
        }

        val merged = (localMatches + groundedResults)
            .distinctBy { "${it.phoneNumber}_${it.departmentName.lowercase()}" }

        return merged to groundingSources
    }

    private fun extractVerifiedSources(metadata: GroundingMetadata?): List<VerifiedSource> {
        if (metadata == null) return emptyList()
        return metadata.groundingChunks.mapNotNull { chunk ->
            val web = chunk.web ?: return@mapNotNull null
            val url = web.uri?.trim().orEmpty()
            if (url.isEmpty()) return@mapNotNull null
            val title = web.title?.trim().orEmpty().ifEmpty { extractDomain(url) }
            val domain = extractDomain(url)
            VerifiedSource(
                title = title,
                url = url,
                isOfficialGovDomain = isAuthoritativeGovDomain(domain)
            )
        }.distinctBy { it.url }
    }

    private fun extractDomain(url: String): String {
        return try {
            URI(url).host?.removePrefix("www.").orEmpty().ifEmpty { url }
        } catch (_: Exception) {
            url
        }
    }

    private fun isAuthoritativeGovDomain(domain: String): Boolean {
        val d = domain.lowercase()
        return d.endsWith(".gov.in") || d.endsWith(".nic.in") || d == "gov.in" || d.endsWith(".gov")
    }

    private fun extractJsonObjectSafely(raw: String): JSONObject? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            JSONObject(trimmed.substring(start, end + 1))
        } catch (e: Exception) {
            Log.w(TAG, "Could not parse grounded JSON object", e)
            null
        }
    }
}
