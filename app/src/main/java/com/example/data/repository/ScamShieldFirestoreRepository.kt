package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CommunityNumberStats
import com.example.data.model.CommunityPhoneReport
import com.example.data.model.ReportCategory
import com.example.data.model.ScanHistoryItem
import com.example.data.model.UserProfile
import com.example.data.util.PrivacySanitizer
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ScamShieldFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Shield User").take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "saveHistoryConsent" to true,
                    "totalScans" to 0L,
                    "reportsSubmitted" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHistoryConsent(userId: String, consent: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile update." }
            db.collection("users").document(uid).update(
                mapOf(
                    "saveHistoryConsent" to consent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeScanHistory(userId: String): Flow<List<ScanHistoryItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/scan_history"
        emitAll(
            db.collection("users").document(userId).collection("scan_history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScanHistoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveScanHistory(
        userId: String,
        entryType: String,
        rawQuery: String,
        riskScore: Int,
        verdict: String,
        category: String,
        summary: String,
        phoneNumberNormalized: String? = null
    ): Result<Unit> {
        var docPath = "users/$userId/scan_history"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user scan history write." }
            require(entryType == "MESSAGE_SCAN" || entryType == "PHONE_LOOKUP") {
                "Invalid entryType."
            }
            val safeQuery = PrivacySanitizer.redactSensitiveTokensForHistory(rawQuery)
                .ifBlank { "Query" }
                .take(2000)
            val safeSummary = PrivacySanitizer.redactSensitiveTokensForHistory(summary)
                .ifBlank { "Analysis complete" }
                .take(1000)
            val docRef = db.collection("users").document(uid)
                .collection("scan_history").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "entryType" to entryType,
                "queryText" to safeQuery,
                "riskScore" to riskScore.coerceIn(0, 100).toLong(),
                "verdict" to verdict.ifBlank { "INSUFFICIENT_INFORMATION" }.take(48),
                "category" to category.ifBlank { "General" }.take(80),
                "summary" to safeSummary,
                "phoneNumberNormalized" to phoneNumberNormalized?.takeIf { it.isNotBlank() }?.take(32),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(docRef, payload)
            val userRef = db.collection("users").document(uid)
            if (userRef.get().await().exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "totalScans" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteScanHistoryItem(userId: String, scanId: String): Result<Unit> {
        val docPath = "users/$userId/scan_history/$scanId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user delete." }
            require(scanId.isNotBlank()) { "Scan ID must not be blank." }
            db.collection("users").document(uid)
                .collection("scan_history").document(scanId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllScanHistory(userId: String): Result<Unit> {
        val path = "users/$userId/scan_history"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user history wipe." }
            val docs = db.collection("users").document(uid)
                .collection("scan_history")
                .get()
                .await()
                .documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user account wipe." }
            clearAllScanHistory(uid).getOrThrow()

            // Also delete user's authored public reports if any
            val authoredReports = db.collection("phone_reports")
                .whereEqualTo("authorId", uid)
                .get()
                .await()
                .documents
            authoredReports.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }

            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeApprovedReports(normalizedNumber: String? = null): Flow<List<CommunityPhoneReport>> = flow {
        val uid = requireUserId()
        val path = "phone_reports"
        val baseQuery = db.collection(path)
            .whereEqualTo("moderationStatus", "APPROVED")
        val finalQuery = if (!normalizedNumber.isNullOrBlank()) {
            baseQuery.whereEqualTo("normalizedNumber", normalizedNumber)
        } else {
            baseQuery
        }

        emitAll(
            finalQuery.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPhoneReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun computeStatsForReports(reports: List<CommunityPhoneReport>): CommunityNumberStats {
        if (reports.isEmpty()) {
            return CommunityNumberStats(totalReports = 0, scamReportCount = 0, trustScore = 0)
        }
        val scamCount = reports.count { it.scamReport }
        val avgRating = reports.map { it.rating.coerceIn(1L, 5L) }.average()
        val trust = ((avgRating / 5.0) * 100.0).toInt().coerceIn(0, 100)
        return CommunityNumberStats(
            totalReports = reports.size,
            scamReportCount = scamCount,
            trustScore = trust
        )
    }

    suspend fun submitCommunityReport(
        normalizedNumber: String,
        countryName: String,
        category: ReportCategory,
        scamReport: Boolean,
        rating: Int,
        comment: String
    ): Result<Unit> {
        var docPath = "phone_reports"
        return try {
            val uid = requireUserId()
            val cleanNumber = normalizedNumber.trim()
            require(cleanNumber.length in 3..24) {
                "Phone number must be between 3 and 24 characters."
            }
            val moderation = PrivacySanitizer.moderateCommunityComment(comment)
            require(moderation.allowed) {
                moderation.reason ?: "Comment did not pass community moderation."
            }

            val safeAlias = PrivacySanitizer.buildSafeAlias(auth.currentUser?.displayName, uid)
            val docRef = db.collection("phone_reports").document()
            docPath = docRef.path

            val payload = mapOf(
                "authorId" to uid,
                "authorAlias" to safeAlias,
                "normalizedNumber" to cleanNumber,
                "countryName" to countryName.ifBlank { "Unknown" }.take(60),
                "category" to category.name,
                "scamReport" to scamReport,
                "rating" to rating.coerceIn(1, 5).toLong(),
                "comment" to comment.trim(),
                "helpfulCount" to 0L,
                "unhelpfulCount" to 0L,
                "moderationStatus" to "APPROVED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(docRef, payload)
            val userRef = db.collection("users").document(uid)
            if (userRef.get().await().exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "reportsSubmitted" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun voteOnReport(reportId: String, helpful: Boolean): Result<Unit> {
        val docPath = "phone_reports/$reportId"
        return try {
            val uid = requireUserId()
            require(reportId.isNotBlank()) { "Report ID cannot be blank." }
            val reportRef = db.collection("phone_reports").document(reportId)
            val voteRef = reportRef.collection("votes").document(uid)

            val existingVote = voteRef.get().await()
            if (existingVote.exists()) {
                return Result.failure(IllegalStateException("You have already voted on this report."))
            }

            val batch = db.batch()
            batch.set(
                voteRef,
                mapOf(
                    "voterId" to uid,
                    "voteType" to if (helpful) "HELPFUL" else "UNHELPFUL",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val countField = if (helpful) "helpfulCount" else "unhelpfulCount"
            batch.update(
                reportRef,
                mapOf(
                    countField to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun flagReportForModeration(reportId: String): Result<Unit> {
        val docPath = "phone_reports/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "Report ID cannot be blank." }
            db.collection("phone_reports").document(reportId).update(
                mapOf(
                    "moderationStatus" to "FLAGGED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnReport(reportId: String): Result<Unit> {
        val docPath = "phone_reports/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "Report ID cannot be blank." }
            db.collection("phone_reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
