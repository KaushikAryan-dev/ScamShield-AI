package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MessageScanResult
import com.example.data.model.PhoneFormatInfo
import com.example.data.model.PhoneVerificationResult
import com.example.data.repository.GeminiScamRepository
import com.example.data.util.OfficialGovDirectory
import com.example.data.util.PhoneNumberParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Isolated ViewModel for Guest Mode (Limited Access).
 * Does NOT instantiate or query FirebaseFirestore, keeping unauthenticated usage
 * compliant with zero-trust Firestore rules.
 */
class GuestViewModel(
    private val geminiRepo: GeminiScamRepository = GeminiScamRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "GuestVM"
        const val MAX_GUEST_MESSAGE_SCANS = 3
        const val MAX_GUEST_PHONE_LOOKUPS = 3
    }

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

    private val _guestMessageScansUsed = MutableStateFlow(0)
    val guestMessageScansUsed: StateFlow<Int> = _guestMessageScansUsed.asStateFlow()

    private val _guestPhoneLookupsUsed = MutableStateFlow(0)
    val guestPhoneLookupsUsed: StateFlow<Int> = _guestPhoneLookupsUsed.asStateFlow()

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

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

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

    fun analyzeMessage(overrideText: String? = null) {
        val text = (overrideText ?: _messageInput.value).trim()
        if (text.isEmpty()) {
            _messageScanState.value = UiState.Error("Please paste an SMS, WhatsApp message, email, or text to scan.")
            return
        }
        if (overrideText != null) {
            _messageInput.value = overrideText
        }
        if (_guestMessageScansUsed.value >= MAX_GUEST_MESSAGE_SCANS) {
            _messageScanState.value = UiState.Error(
                "Guest limit reached ($MAX_GUEST_MESSAGE_SCANS/$MAX_GUEST_MESSAGE_SCANS message scans). Sign in with Google for unlimited scans and cloud history."
            )
            return
        }

        viewModelScope.launch {
            _scanProgress.value = 10
            _messageScanState.value = UiState.Loading
            try {
                val result = geminiRepo.analyzeMessage(text) { progress ->
                    _scanProgress.value = progress
                }
                _scanProgress.value = 100
                _guestMessageScansUsed.value = _guestMessageScansUsed.value + 1
                _messageScanState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Guest message scan timed out", e)
                _messageScanState.value = UiState.Error("AI scan timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Guest message scan failed", e)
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
        if (_guestPhoneLookupsUsed.value >= MAX_GUEST_PHONE_LOOKUPS) {
            _phoneLookupState.value = UiState.Error(
                "Guest limit reached ($MAX_GUEST_PHONE_LOOKUPS/$MAX_GUEST_PHONE_LOOKUPS phone lookups). Sign in with Google for unlimited lookups and community reports."
            )
            return
        }

        val formatInfo = PhoneNumberParser.parse(raw)
        _parsedPhoneInfo.value = formatInfo

        viewModelScope.launch {
            _phoneLookupState.value = UiState.Loading
            try {
                val result = geminiRepo.verifyPhoneNumber(
                    formatInfo = formatInfo,
                    communityReportCount = 0,
                    communityScamCount = 0
                )
                _guestPhoneLookupsUsed.value = _guestPhoneLookupsUsed.value + 1
                _phoneLookupState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Guest phone lookup timed out", e)
                _phoneLookupState.value = UiState.Error("Verification timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Guest phone lookup failed", e)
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
                Log.e(TAG, "Guest gov search timed out", e)
                _govSearchState.value = UiState.Error("Government directory search timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Guest gov search failed", e)
                _govSearchState.value = UiState.Error(
                    e.localizedMessage ?: "Failed to search official government directories."
                )
            }
        }
    }

    fun notifyRequiresSignIn(featureName: String) {
        viewModelScope.launch {
            _snackbarEvents.emit("Sign in with Google to access $featureName.")
        }
    }
}
