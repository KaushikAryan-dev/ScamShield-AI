package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CommunityNumberStats
import com.example.data.repository.GeminiScamRepository
import com.example.data.repository.ScamShieldFirestoreRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOut
import com.example.ui.components.SubmitCommunityReportDialog
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.GuestLockedCommunityScreen
import com.example.ui.screens.GuestProfileScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MessageScanScreen
import com.example.ui.screens.NumberLookupScreen
import com.example.ui.screens.ProfileHistoryScreen
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyMidnight
import com.example.ui.theme.ScamShieldTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.GuestViewModel
import com.example.ui.viewmodel.LookupSubTab
import com.example.ui.viewmodel.ScamShieldViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before rendering Compose UI or creating ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            ScamShieldTheme(darkTheme = true) {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    LaunchedEffect(user) {
        if (user != null) {
            isGuestMode = false
        }
    }

    if (user == null) {
        if (isGuestMode) {
            ScamShieldGuestShell(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = auth.currentUser
                },
                onExitGuest = { isGuestMode = false }
            )
        } else {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = auth.currentUser
                },
                onContinueAsGuest = { isGuestMode = true }
            )
        }
    } else {
        key(user.uid) {
            ScamShieldAuthenticatedShell(currentUserId = user.uid)
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val navDestinations = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AppTab.SCAN, R.string.nav_scan, Icons.AutoMirrored.Filled.ManageSearch, Icons.AutoMirrored.Outlined.ManageSearch, "nav_scan"),
    NavDestination(AppTab.LOOKUP, R.string.nav_lookup, Icons.Filled.PhoneInTalk, Icons.Outlined.PhoneInTalk, "nav_lookup"),
    NavDestination(AppTab.COMMUNITY, R.string.nav_community, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community"),
    NavDestination(AppTab.PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
private fun ScamShieldAuthenticatedShell(currentUserId: String) {
    val viewModel: ScamShieldViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ScamShieldViewModel(
                    firestoreRepo = ScamShieldFirestoreRepository(db),
                    geminiRepo = GeminiScamRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val lookupSubTab by viewModel.lookupSubTab.collectAsStateWithLifecycle()
    val homeQuery by viewModel.homeQuery.collectAsStateWithLifecycle()
    val messageInput by viewModel.messageInput.collectAsStateWithLifecycle()
    val phoneInput by viewModel.phoneInput.collectAsStateWithLifecycle()
    val parsedPhoneInfo by viewModel.parsedPhoneInfo.collectAsStateWithLifecycle()
    val govQuery by viewModel.govQuery.collectAsStateWithLifecycle()
    val govStateFilter by viewModel.govStateFilter.collectAsStateWithLifecycle()
    val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
    val messageScanState by viewModel.messageScanState.collectAsStateWithLifecycle()
    val phoneLookupState by viewModel.phoneLookupState.collectAsStateWithLifecycle()
    val govSearchState by viewModel.govSearchState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val scanHistoryState by viewModel.scanHistoryState.collectAsStateWithLifecycle()
    val communityReportsState by viewModel.communityReportsState.collectAsStateWithLifecycle()
    val showReportForNumber by viewModel.showReportSheetForNumber.collectAsStateWithLifecycle()
    val isSubmittingReport by viewModel.isSubmittingReport.collectAsStateWithLifecycle()
    val reportError by viewModel.reportError.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // System back button returns to Home dashboard from secondary tabs
    BackHandler(enabled = activeTab != AppTab.HOME) {
        viewModel.selectTab(AppTab.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = NavyMidnight,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = NavyDeep,
                        contentColor = Color.White
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyberCyan,
                                    selectedTextColor = CyberCyan,
                                    indicatorColor = NavyElevated,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = NavyDeep,
                        contentColor = Color.White
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyberCyan,
                                    selectedTextColor = CyberCyan,
                                    indicatorColor = NavyElevated,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp)) {
                        when (activeTab) {
                            AppTab.HOME -> HomeDashboardScreen(
                                homeQuery = homeQuery,
                                userProfile = userProfile,
                                communityReportsState = communityReportsState,
                                scanHistoryState = scanHistoryState,
                                onQueryChange = viewModel::updateHomeQuery,
                                onScanMessageClick = viewModel::launchScanFromHome,
                                onCheckNumberClick = viewModel::launchLookupFromHome,
                                onOpenGovNumbers = viewModel::openGovFinderFromHome,
                                onOpenCommunity = { viewModel.selectTab(AppTab.COMMUNITY) },
                                onOpenRecentScans = { viewModel.selectTab(AppTab.PROFILE) },
                                onInspectNumber = { num ->
                                    viewModel.selectTab(AppTab.LOOKUP)
                                    viewModel.selectLookupSubTab(LookupSubTab.VERIFY_NUMBER)
                                    viewModel.verifyPhoneNumber(num)
                                }
                            )

                            AppTab.SCAN -> MessageScanScreen(
                                messageInput = messageInput,
                                scanProgress = scanProgress,
                                scanState = messageScanState,
                                saveHistoryConsent = userProfile?.saveHistoryConsent ?: true,
                                onMessageChange = viewModel::updateMessageInput,
                                onAnalyzeClick = { viewModel.analyzeMessage() },
                                onToggleSaveHistory = viewModel::updateHistoryConsent
                            )

                            AppTab.LOOKUP -> {
                                val normalizedCurrent = parsedPhoneInfo?.normalizedNumber
                                    ?.takeIf { it.isNotBlank() }
                                    ?: phoneInput.trim()
                                NumberLookupScreen(
                                    subTab = lookupSubTab,
                                    phoneInput = phoneInput,
                                    parsedPhoneInfo = parsedPhoneInfo,
                                    phoneLookupState = phoneLookupState,
                                    govQuery = govQuery,
                                    govStateFilter = govStateFilter,
                                    govSearchState = govSearchState,
                                    currentUserId = currentUserId,
                                    reportsForCurrentNumber = viewModel.reportsForNumber(normalizedCurrent),
                                    statsForCurrentNumber = viewModel.statsForNumber(normalizedCurrent),
                                    onSubTabChange = viewModel::selectLookupSubTab,
                                    onPhoneInputChange = viewModel::updatePhoneInput,
                                    onVerifyPhoneClick = { viewModel.verifyPhoneNumber() },
                                    onQuickCheckNumber = { num -> viewModel.verifyPhoneNumber(num) },
                                    onGovQueryChange = viewModel::updateGovQuery,
                                    onGovStateChange = viewModel::updateGovStateFilter,
                                    onGovLiveSearchClick = viewModel::searchGovernmentNumbersOnline,
                                    onReportNumberClick = { num -> viewModel.openReportDialog(num) },
                                    onVoteReport = viewModel::voteOnReport,
                                    onFlagReport = viewModel::flagReport,
                                    onDeleteReport = viewModel::deleteOwnReport
                                )
                            }

                            AppTab.COMMUNITY -> CommunityScreen(
                                reportsState = communityReportsState,
                                currentUserId = currentUserId,
                                onOpenReportDialog = { viewModel.openReportDialog() },
                                onHelpful = { id -> viewModel.voteOnReport(id, helpful = true) },
                                onUnhelpful = { id -> viewModel.voteOnReport(id, helpful = false) },
                                onFlag = viewModel::flagReport,
                                onDelete = viewModel::deleteOwnReport,
                                onInspectNumber = { num ->
                                    viewModel.selectTab(AppTab.LOOKUP)
                                    viewModel.selectLookupSubTab(LookupSubTab.VERIFY_NUMBER)
                                    viewModel.verifyPhoneNumber(num)
                                }
                            )

                            AppTab.PROFILE -> ProfileHistoryScreen(
                                userProfile = userProfile,
                                scanHistoryState = scanHistoryState,
                                onToggleHistoryConsent = viewModel::updateHistoryConsent,
                                onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                onClearAllHistory = viewModel::clearAllHistory,
                                onInspectNumber = { num ->
                                    viewModel.selectTab(AppTab.LOOKUP)
                                    viewModel.selectLookupSubTab(LookupSubTab.VERIFY_NUMBER)
                                    viewModel.verifyPhoneNumber(num)
                                },
                                onReportNumber = { num -> viewModel.openReportDialog(num) },
                                onSignOutClick = {
                                    signOut(credentialManager, scope)
                                },
                                onDeleteAccountAndDataClick = {
                                    viewModel.deleteAllDataAndAccount {
                                        signOut(credentialManager, scope)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    showReportForNumber?.let { initialNumber ->
        SubmitCommunityReportDialog(
            initialNumber = initialNumber,
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            onDismiss = viewModel::dismissReportDialog,
            onSubmit = viewModel::submitCommunityReport
        )
    }
}

@Composable
private fun ScamShieldGuestShell(
    onAuthSuccess: () -> Unit,
    onExitGuest: () -> Unit
) {
    val guestViewModel: GuestViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by guestViewModel.activeTab.collectAsStateWithLifecycle()
    val lookupSubTab by guestViewModel.lookupSubTab.collectAsStateWithLifecycle()
    val homeQuery by guestViewModel.homeQuery.collectAsStateWithLifecycle()
    val messageInput by guestViewModel.messageInput.collectAsStateWithLifecycle()
    val phoneInput by guestViewModel.phoneInput.collectAsStateWithLifecycle()
    val parsedPhoneInfo by guestViewModel.parsedPhoneInfo.collectAsStateWithLifecycle()
    val govQuery by guestViewModel.govQuery.collectAsStateWithLifecycle()
    val govStateFilter by guestViewModel.govStateFilter.collectAsStateWithLifecycle()
    val scanProgress by guestViewModel.scanProgress.collectAsStateWithLifecycle()
    val guestScansUsed by guestViewModel.guestMessageScansUsed.collectAsStateWithLifecycle()
    val guestLookupsUsed by guestViewModel.guestPhoneLookupsUsed.collectAsStateWithLifecycle()
    val messageScanState by guestViewModel.messageScanState.collectAsStateWithLifecycle()
    val phoneLookupState by guestViewModel.phoneLookupState.collectAsStateWithLifecycle()
    val govSearchState by guestViewModel.govSearchState.collectAsStateWithLifecycle()

    val scansRemaining = (GuestViewModel.MAX_GUEST_MESSAGE_SCANS - guestScansUsed).coerceAtLeast(0)
    val lookupsRemaining = (GuestViewModel.MAX_GUEST_PHONE_LOOKUPS - guestLookupsUsed).coerceAtLeast(0)

    LaunchedEffect(guestViewModel) {
        guestViewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = activeTab != AppTab.HOME) {
        guestViewModel.selectTab(AppTab.HOME)
    }

    val triggerGoogleSignIn: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onAuthError = { err ->
                scope.launch { snackbarHostState.showSnackbar(err) }
            },
            scope = scope
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = NavyMidnight,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = NavyDeep,
                        contentColor = Color.White
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { guestViewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyberCyan,
                                    selectedTextColor = CyberCyan,
                                    indicatorColor = NavyElevated,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = NavyDeep,
                        contentColor = Color.White
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { guestViewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyberCyan,
                                    selectedTextColor = CyberCyan,
                                    indicatorColor = NavyElevated,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp)) {
                        when (activeTab) {
                            AppTab.HOME -> HomeDashboardScreen(
                                homeQuery = homeQuery,
                                userProfile = null,
                                communityReportsState = UiState.Success(emptyList()),
                                scanHistoryState = UiState.Success(emptyList()),
                                onQueryChange = guestViewModel::updateHomeQuery,
                                onScanMessageClick = guestViewModel::launchScanFromHome,
                                onCheckNumberClick = guestViewModel::launchLookupFromHome,
                                onOpenGovNumbers = guestViewModel::openGovFinderFromHome,
                                onOpenCommunity = { guestViewModel.selectTab(AppTab.COMMUNITY) },
                                onOpenRecentScans = { guestViewModel.selectTab(AppTab.PROFILE) },
                                onInspectNumber = { num ->
                                    guestViewModel.selectTab(AppTab.LOOKUP)
                                    guestViewModel.selectLookupSubTab(LookupSubTab.VERIFY_NUMBER)
                                    guestViewModel.verifyPhoneNumber(num)
                                },
                                isGuestMode = true,
                                onSignInClick = triggerGoogleSignIn
                            )

                            AppTab.SCAN -> MessageScanScreen(
                                messageInput = messageInput,
                                scanProgress = scanProgress,
                                scanState = messageScanState,
                                saveHistoryConsent = false,
                                onMessageChange = guestViewModel::updateMessageInput,
                                onAnalyzeClick = { guestViewModel.analyzeMessage() },
                                onToggleSaveHistory = {
                                    guestViewModel.notifyRequiresSignIn("saving scan history")
                                },
                                isGuestMode = true,
                                guestScansRemaining = scansRemaining
                            )

                            AppTab.LOOKUP -> NumberLookupScreen(
                                subTab = lookupSubTab,
                                phoneInput = phoneInput,
                                parsedPhoneInfo = parsedPhoneInfo,
                                phoneLookupState = phoneLookupState,
                                govQuery = govQuery,
                                govStateFilter = govStateFilter,
                                govSearchState = govSearchState,
                                currentUserId = "",
                                reportsForCurrentNumber = emptyList(),
                                statsForCurrentNumber = CommunityNumberStats(
                                    totalReports = 0,
                                    scamReportCount = 0,
                                    trustScore = 0
                                ),
                                onSubTabChange = guestViewModel::selectLookupSubTab,
                                onPhoneInputChange = guestViewModel::updatePhoneInput,
                                onVerifyPhoneClick = { guestViewModel.verifyPhoneNumber() },
                                onQuickCheckNumber = { num -> guestViewModel.verifyPhoneNumber(num) },
                                onGovQueryChange = guestViewModel::updateGovQuery,
                                onGovStateChange = guestViewModel::updateGovStateFilter,
                                onGovLiveSearchClick = guestViewModel::searchGovernmentNumbersOnline,
                                onReportNumberClick = {
                                    guestViewModel.notifyRequiresSignIn("community scam reporting")
                                },
                                onVoteReport = { _, _ ->
                                    guestViewModel.notifyRequiresSignIn("community voting")
                                },
                                onFlagReport = {
                                    guestViewModel.notifyRequiresSignIn("report moderation")
                                },
                                onDeleteReport = {},
                                isGuestMode = true,
                                guestLookupsRemaining = lookupsRemaining,
                                onSignInClick = triggerGoogleSignIn
                            )

                            AppTab.COMMUNITY -> GuestLockedCommunityScreen(
                                onSignInClick = triggerGoogleSignIn
                            )

                            AppTab.PROFILE -> GuestProfileScreen(
                                messageScansRemaining = scansRemaining,
                                phoneLookupsRemaining = lookupsRemaining,
                                onSignInClick = triggerGoogleSignIn,
                                onExitGuestClick = onExitGuest
                            )
                        }
                    }
                }
            }
        }
    }
}
