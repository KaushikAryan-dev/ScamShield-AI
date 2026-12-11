package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CommunityNumberStats
import com.example.data.model.CommunityPhoneReport
import com.example.data.model.GovernmentContactResult
import com.example.data.model.MessageScanResult
import com.example.data.model.PhoneFormatInfo
import com.example.data.model.PhoneVerificationResult
import com.example.data.model.ReportCategory
import com.example.data.model.ScanHistoryItem
import com.example.data.model.UserProfile
import com.example.data.model.VerifiedSource
import com.example.data.repository.GeminiScamRepository
import com.example.data.repository.ScamShieldFirestoreRepository
import com.example.data.util.OfficialGovDirectory
import com.example.data.util.PhoneNumberParser
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    HOME,
    SCAN,
    LOOKUP,
    COMMUNITY,
    PROFILE
}

enum class LookupSubTab {
    VERIFY_NUMBER,
    GOV_DIRECTORY
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class GovSearchData(
    val contacts: List<GovernmentContactResult>,
    val groundingSources: List<VerifiedSource>,
    val isLiveSearch: Boolean
)

class ScamShieldViewModel(
    private val firestoreRepo: ScamShieldFirestoreRepository,
    private val geminiRepo: GeminiScamRepository,
    val currentUserId: String
) : ViewModel() {

    private val _activeTab = MutableStateFlow(AppTab.HOME)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _lookupSubTab = MutableStateFlow(LookupSubTab.VERIFY_NUMBER)
    val lookupSubTab: StateFlow<LookupSubTab> = _lookupSubTab.asStateFlow()

    private val _homeQuery = MutableStateFlow("")
    val homeQuery: StateFlow<String> = _homeQuery.asStateFlow()

    private val _messageInput = MutableStateFlow("")
    val messageInput: StateFlow<String> = _messageInput.asStateFlow()

    private val _phoneInput = MutableStateFlow("")
    val phoneInput: StateFlow<String> = _phoneInput.asStateFlow()

    private val _parsedPhoneInfo = MutableStateFlow<PhoneFormatInfo?>(null)
    val parsedPhoneInfo: StateFlow<PhoneFormatInfo?> = _parsedPhoneInfo.asStateFlow()

    private val _govQuery = MutableStateFlow("")
    val govQuery: StateFlow<String> = _govQuery.asStateFlow()

    private val _govStateFilter = MutableStateFlow("All India")
    val govStateFilter: StateFlow<String> = _govStateFilter.asStateFlow()

    private val _scanProgress = MutableStateFlow(0)
    val scanProgress: StateFlow<Int> = _scanProgress.asStateFlow()

    private val _messageScanState = MutableStateFlow<UiState<MessageScanResult>>(UiState.Idle)
    val messageScanState: StateFlow<UiState<MessageScanResult>> = _messageScanState.asStateFlow()

    private val _phoneLookupState = MutableStateFlow<UiState<PhoneVerificationResult>>(UiState.Idle)
    val phoneLookupState: StateFlow<UiState<PhoneVerificationResult>> = _phoneLookupState.asStateFlow()

    private val _govSearchState = MutableStateFlow<UiState<GovSearchData>>(
        UiState.Success(
            GovSearchData(
                contacts = OfficialGovDirectory.verifiedContacts,
                groundingSources = emptyList(),
                isLiveSearch = false
            )
        )
    )
    val govSearchState: StateFlow<UiState<GovSearchData>> = _govSearchState.asStateFlow()

    private val _isSubmittingReport = MutableStateFlow(false)
    val isSubmittingReport: StateFlow<Boolean> = _isSubmittingReport.asStateFlow()

    private val _reportError = MutableStateFlow<String?>(null)
    val reportError: StateFlow<String?> = _reportError.asStateFlow()

    private val _showReportSheetForNumber = MutableStateFlow<String?>(null)
    val showReportSheetForNumber: StateFlow<String?> = _showReportSheetForNumber.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val userProfile: StateFlow<UserProfile?> = firestoreRepo.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing user profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val scanHistoryState: StateFlow<UiState<List<ScanHistoryItem>>> =
        firestoreRepo.observeScanHistory(currentUserId)
            .map<List<ScanHistoryItem>, UiState<List<ScanHistoryItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing scan history", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load scan history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val communityReportsState: StateFlow<UiState<List<CommunityPhoneReport>>> =
        firestoreRepo.observeApprovedReports(normalizedNumber = null)
            .map<List<CommunityPhoneReport>, UiState<List<CommunityPhoneReport>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing community reports", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load community reports"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                firestoreRepo.ensureUserProfile(user)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun selectLookupSubTab(subTab: LookupSubTab) {
        _lookupSubTab.value = subTab
    }

    fun updateHomeQuery(text: String) {
        _homeQuery.value = text
    }

    fun updateMessageInput(text: String) {
        _messageInput.value = text
    }

    fun updatePhoneInput(text: String) {
        _phoneInput.value = text
        _parsedPhoneInfo.value = if (text.isBlank()) null else PhoneNumberParser.parse(text)
    }

    fun updateGovQuery(text: String) {
        _govQuery.value = text
        // Instant local filtering while user types
        val local = OfficialGovDirectory.filterLocal(text, _govStateFilter.value)
        _govSearchState.value = UiState.Success(
            GovSearchData(contacts = local, groundingSources = emptyList(), isLiveSearch = false)
        )
    }

    fun updateGovStateFilter(state: String) {
        _govStateFilter.value = state
        val local = OfficialGovDirectory.filterLocal(_govQuery.value, state)
        _govSearchState.value = UiState.Success(
            GovSearchData(contacts = local, groundingSources = emptyList(), isLiveSearch = false)
        )
    }

    fun launchScanFromHome() {
        val q = _homeQuery.value.trim()
        if (q.isNotEmpty()) {
            _messageInput.value = q
        }
        _activeTab.value = AppTab.SCAN
        if (q.isNotEmpty()) {
            analyzeMessage()
        }
    }

    fun launchLookupFromHome() {
        val q = _homeQuery.value.trim()
        if (q.isNotEmpty()) {
            updatePhoneInput(q)
        }
        _lookupSubTab.value = LookupSubTab.VERIFY_NUMBER
        _activeTab.value = AppTab.LOOKUP
        if (q.isNotEmpty()) {
            verifyPhoneNumber()
        }
    }

    fun openGovFinderFromHome() {
        _lookupSubTab.value = LookupSubTab.GOV_DIRECTORY
        _activeTab.value = AppTab.LOOKUP
    }

    fun openReportDialog(prefillNumber: String = "") {
        _reportError.value = null
        _showReportSheetForNumber.value = prefillNumber
    }

    fun dismissReportDialog() {
        _showReportSheetForNumber.value = null
        _reportError.value = null
    }

    fun analyzeMessage(overrideText: String? = null) {
        val text = (overrideText ?: _messageInput.value).trim()
        if (text.isEmpty()) {
            _messageScanState.value = UiState.Error("Please paste an SMS, WhatsApp message, email, or text to scan.")
            return
        }
        if (overrideText != null) {
            _messageInput.value = overrideText
        }

        viewModelScope.launch {
            _scanProgress.value = 10
            _messageScanState.value = UiState.Loading
            try {
                val result = geminiRepo.analyzeMessage(text) { progress ->
                    _scanProgress.value = progress
                }
                _scanProgress.value = 100
                _messageScanState.value = UiState.Success(result)

                val consent = userProfile.value?.saveHistoryConsent ?: true
                if (consent) {
                    firestoreRepo.saveScanHistory(
                        userId = currentUserId,
                        entryType = "MESSAGE_SCAN",
                        rawQuery = text,
                        riskScore = result.riskScore,
                        verdict = result.riskLevel.name,
                        category = result.scamType,
                        summary = result.explanation
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Message scan timed out", e)
                _messageScanState.value = UiState.Error("AI scan timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Message scan failed", e)
                _messageScanState.value = UiState.Error(
                    e.localizedMessage ?: "Unable to analyze message right now."
                )
            }
        }
    }

    fun verifyPhoneNumber(overrideNumber: String? = null) {
        val raw = (overrideNumber ?: _phoneInput.value).trim()
        if (raw.isEmpty()) {
            _phoneLookupState.value = UiState.Error("Please enter a phone number or helpline shortcode.")
            return
        }
        if (overrideNumber != null) {
            updatePhoneInput(overrideNumber)
        }
        val formatInfo = PhoneNumberParser.parse(raw)
        _parsedPhoneInfo.value = formatInfo

        val normalized = formatInfo.normalizedNumber.ifBlank { raw }
        val existingReports = (communityReportsState.value as? UiState.Success)?.data
            ?.filter { it.normalizedNumber == normalized }
            .orEmpty()
        val stats = firestoreRepo.computeStatsForReports(existingReports)

        viewModelScope.launch {
            _phoneLookupState.value = UiState.Loading
            try {
                val result = geminiRepo.verifyPhoneNumber(
                    formatInfo = formatInfo,
                    communityReportCount = stats.totalReports,
                    communityScamCount = stats.scamReportCount
                )
                _phoneLookupState.value = UiState.Success(result)

                val consent = userProfile.value?.saveHistoryConsent ?: true
                if (consent) {
                    val riskScore = when (result.classification) {
                        com.example.data.model.PhoneClassification.OFFICIALLY_VERIFIED -> 5
                        com.example.data.model.PhoneClassification.POTENTIALLY_SUSPICIOUS -> 78
                        com.example.data.model.PhoneClassification.COMMUNITY_REPORTED -> 50
                        com.example.data.model.PhoneClassification.INSUFFICIENT_INFORMATION -> 45
                    }
                    firestoreRepo.saveScanHistory(
                        userId = currentUserId,
                        entryType = "PHONE_LOOKUP",
                        rawQuery = raw,
                        riskScore = riskScore,
                        verdict = result.classification.name,
                        category = result.entityType.label,
                        summary = result.summary,
                        phoneNumberNormalized = normalized
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Phone verification timed out", e)
                _phoneLookupState.value = UiState.Error("Verification timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Phone verification failed", e)
                _phoneLookupState.value = UiState.Error(
                    e.localizedMessage ?: "Phone verification failed."
                )
            }
        }
    }

    fun searchGovernmentNumbersOnline() {
        val query = _govQuery.value.trim()
        val state = _govStateFilter.value
        viewModelScope.launch {
            _govSearchState.value = UiState.Loading
            try {
                val (contacts, sources) = geminiRepo.searchOfficialGovernmentNumbers(query, state)
                _govSearchState.value = UiState.Success(
                    GovSearchData(
                        contacts = contacts,
                        groundingSources = sources,
                        isLiveSearch = true
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gov search timed out", e)
                _govSearchState.value = UiState.Error("Government directory search timed out. Showing verified offline records or try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gov search failed", e)
                _govSearchState.value = UiState.Error(
                    e.localizedMessage ?: "Failed to search official government directories."
                )
            }
        }
    }

    fun reportsForNumber(normalizedNumber: String): List<CommunityPhoneReport> {
        val all = (communityReportsState.value as? UiState.Success)?.data.orEmpty()
        return all.filter { it.normalizedNumber == normalizedNumber }
    }

    fun statsForNumber(normalizedNumber: String): CommunityNumberStats {
        return firestoreRepo.computeStatsForReports(reportsForNumber(normalizedNumber))
    }

    fun submitCommunityReport(
        rawNumber: String,
        category: ReportCategory,
        scamReport: Boolean,
        rating: Int,
        comment: String
    ) {
        val parsed = PhoneNumberParser.parse(rawNumber)
        val normalized = parsed.normalizedNumber.ifBlank { rawNumber.trim() }
        if (normalized.length < 3) {
            _reportError.value = "Please enter a valid phone number."
            return
        }

        viewModelScope.launch {
            _isSubmittingReport.value = true
            _reportError.value = null
            val result = firestoreRepo.submitCommunityReport(
                normalizedNumber = normalized,
                countryName = parsed.countryName,
                category = category,
                scamReport = scamReport,
                rating = rating,
                comment = comment
            )
            _isSubmittingReport.value = false
            result.onSuccess {
                _showReportSheetForNumber.value = null
                _snackbarEvents.emit("Community report published safely.")
            }.onFailure { err ->
                _reportError.value = err.localizedMessage ?: "Failed to submit report."
            }
        }
    }

    fun voteOnReport(reportId: String, helpful: Boolean) {
        viewModelScope.launch {
            val result = firestoreRepo.voteOnReport(reportId, helpful)
            result.onSuccess {
                _snackbarEvents.emit(if (helpful) "Marked report as helpful." else "Marked report as unhelpful.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Vote could not be recorded.")
            }
        }
    }

    fun flagReport(reportId: String) {
        viewModelScope.launch {
            val result = firestoreRepo.flagReportForModeration(reportId)
            result.onSuccess {
                _snackbarEvents.emit("Report flagged and hidden for moderation review.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Failed to flag report.")
            }
        }
    }

    fun deleteOwnReport(reportId: String) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteOwnReport(reportId)
            result.onSuccess {
                _snackbarEvents.emit("Your report was deleted.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Failed to delete report.")
            }
        }
    }

    fun updateHistoryConsent(consent: Boolean) {
        viewModelScope.launch {
            val result = firestoreRepo.updateHistoryConsent(currentUserId, consent)
            result.onSuccess {
                _snackbarEvents.emit(
                    if (consent) "Private history saving enabled."
                    else "History saving paused. Scans remain ephemeral."
                )
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Could not update preference.")
            }
        }
    }

    fun deleteHistoryItem(scanId: String) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteScanHistoryItem(currentUserId, scanId)
            result.onSuccess {
                _snackbarEvents.emit("History entry deleted.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Failed to delete entry.")
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            val result = firestoreRepo.clearAllScanHistory(currentUserId)
            result.onSuccess {
                _snackbarEvents.emit("All scan history cleared.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Failed to clear history.")
            }
        }
    }

    fun deleteAllDataAndAccount(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteAllUserData(currentUserId)
            result.onSuccess {
                try {
                    Firebase.auth.currentUser?.delete()
                } catch (e: Exception) {
                    Log.w(TAG, "Auth delete requires recent login; signing out cleanly.", e)
                }
                onSignedOut()
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Failed to delete user data.")
            }
        }
    }

    private companion object {
        const val TAG = "ScamShieldVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
