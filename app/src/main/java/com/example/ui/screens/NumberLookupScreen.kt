package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CommunityNumberStats
import com.example.data.model.CommunityPhoneReport
import com.example.data.model.GovernmentContactResult
import com.example.data.model.PhoneFormatInfo
import com.example.data.model.PhoneVerificationResult
import com.example.data.model.VerifiedSource
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.ClassificationBadge
import com.example.ui.components.CommunityReportCard
import com.example.ui.components.openDialerWithNumber
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.DangerRedText
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyMidnight
import com.example.ui.theme.NavySurface
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SafeGreenContainer
import com.example.ui.theme.SafeGreenText
import com.example.ui.theme.SuspiciousYellowText
import com.example.ui.viewmodel.GovSearchData
import com.example.ui.viewmodel.LookupSubTab
import com.example.ui.viewmodel.UiState

private val indianStates = listOf(
    "All India",
    "Delhi",
    "Maharashtra",
    "Karnataka",
    "Tamil Nadu",
    "Uttar Pradesh",
    "Gujarat",
    "West Bengal",
    "Telangana"
)

@Composable
fun NumberLookupScreen(
    subTab: LookupSubTab,
    phoneInput: String,
    parsedPhoneInfo: PhoneFormatInfo?,
    phoneLookupState: UiState<PhoneVerificationResult>,
    govQuery: String,
    govStateFilter: String,
    govSearchState: UiState<GovSearchData>,
    currentUserId: String,
    reportsForCurrentNumber: List<CommunityPhoneReport>,
    statsForCurrentNumber: CommunityNumberStats,
    onSubTabChange: (LookupSubTab) -> Unit,
    onPhoneInputChange: (String) -> Unit,
    onVerifyPhoneClick: () -> Unit,
    onQuickCheckNumber: (String) -> Unit,
    onGovQueryChange: (String) -> Unit,
    onGovStateChange: (String) -> Unit,
    onGovLiveSearchClick: () -> Unit,
    onReportNumberClick: (String) -> Unit,
    onVoteReport: (String, Boolean) -> Unit,
    onFlagReport: (String) -> Unit,
    onDeleteReport: (String) -> Unit,
    isGuestMode: Boolean = false,
    guestLookupsRemaining: Int? = null,
    onSignInClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Number Intelligence & Gov Finder",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                if (isGuestMode && guestLookupsRemaining != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SuspiciousYellowText.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SuspiciousYellowText.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Guest Mode: $guestLookupsRemaining / 3 phone verifications left • .gov.in directory open",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuspiciousYellowText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = subTab == LookupSubTab.VERIFY_NUMBER,
                        onClick = { onSubTabChange(LookupSubTab.VERIFY_NUMBER) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("subtab_verify_number")
                    ) {
                        Text("Verify Number")
                    }
                    SegmentedButton(
                        selected = subTab == LookupSubTab.GOV_DIRECTORY,
                        onClick = { onSubTabChange(LookupSubTab.GOV_DIRECTORY) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("subtab_gov_directory")
                    ) {
                        Text("Gov Numbers (.gov.in)")
                    }
                }
            }
        }

        if (subTab == LookupSubTab.VERIFY_NUMBER) {
            item {
                VerifyPhoneInputCard(
                    phoneInput = phoneInput,
                    parsedPhoneInfo = parsedPhoneInfo,
                    isLoading = phoneLookupState is UiState.Loading,
                    onPhoneInputChange = onPhoneInputChange,
                    onVerifyClick = onVerifyPhoneClick,
                    onQuickNumberClick = onQuickCheckNumber
                )
            }

            item {
                AnimatedVisibility(visible = phoneLookupState is UiState.Error) {
                    val err = (phoneLookupState as? UiState.Error)?.message.orEmpty()
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DangerRedContainer,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = DangerRedText,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (phoneLookupState is UiState.Success) {
                val result = phoneLookupState.data
                item {
                    PhoneVerificationResultCard(
                        result = result,
                        stats = statsForCurrentNumber,
                        onReportClick = {
                            onReportNumberClick(
                                result.formatInfo.normalizedNumber.ifBlank { result.formatInfo.rawInput }
                            )
                        }
                    )
                }

                if (isGuestMode) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = NavySurface,
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Community Reviews Locked in Guest Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Sign in with Google to view caller reviews or submit a scam report.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Button(
                                    onClick = onSignInClick,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyberCyan,
                                        contentColor = NavyMidnight
                                    )
                                ) {
                                    Text("Sign In", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Community Reports (${reportsForCurrentNumber.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            OutlinedButton(
                                onClick = {
                                    onReportNumberClick(
                                        result.formatInfo.normalizedNumber.ifBlank { result.formatInfo.rawInput }
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    Icons.Filled.Flag,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Report", color = CyberCyan)
                            }
                        }
                    }

                    if (reportsForCurrentNumber.isEmpty()) {
                        item {
                            AccuracyDisclaimerBanner(
                                text = "No community reports exist for this number yet. Never assume a number is safe solely because no scam reports exist."
                            )
                        }
                    } else {
                        items(reportsForCurrentNumber, key = { it.id }) { report ->
                            CommunityReportCard(
                                report = report,
                                currentUserId = currentUserId,
                                onHelpful = { onVoteReport(report.id, true) },
                                onUnhelpful = { onVoteReport(report.id, false) },
                                onFlag = { onFlagReport(report.id) },
                                onDelete = { onDeleteReport(report.id) }
                            )
                        }
                    }
                }
            }
        } else {
            // Government Official Number Finder
            item {
                GovDirectorySearchCard(
                    govQuery = govQuery,
                    govStateFilter = govStateFilter,
                    isLoading = govSearchState is UiState.Loading,
                    onQueryChange = onGovQueryChange,
                    onStateChange = onGovStateChange,
                    onSearchOnline = onGovLiveSearchClick
                )
            }

            item {
                AnimatedVisibility(visible = govSearchState is UiState.Error) {
                    val err = (govSearchState as? UiState.Error)?.message.orEmpty()
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DangerRedContainer
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = DangerRedText,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (govSearchState is UiState.Success) {
                val data = govSearchState.data
                if (data.contacts.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = NavySurface,
                            border = BorderStroke(1.dp, NavyBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.not_enough_verified_info),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tap \"Search .gov.in Live\" above to query official portals via Google Search grounding.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(data.contacts, key = { it.id }) { contact ->
                        GovernmentContactCard(contact = contact)
                    }
                }

                if (data.groundingSources.isNotEmpty()) {
                    item {
                        VerifiedSourcesSection(sources = data.groundingSources)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerifyPhoneInputCard(
    phoneInput: String,
    parsedPhoneInfo: PhoneFormatInfo?,
    isLoading: Boolean,
    onPhoneInputChange: (String) -> Unit,
    onVerifyClick: () -> Unit,
    onQuickNumberClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = phoneInput,
                onValueChange = onPhoneInputChange,
                label = { Text("Phone Number or Helpline Code") },
                placeholder = { Text("+91 98765 43210 or 1930") },
                leadingIcon = {
                    Icon(Icons.Filled.PhoneInTalk, contentDescription = null, tint = CyberCyan)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(onSearch = { onVerifyClick() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = NavyBorder,
                    focusedContainerColor = NavyDeep,
                    unfocusedContainerColor = NavyDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_lookup_input")
            )

            if (parsedPhoneInfo != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoPill("Country: ${parsedPhoneInfo.countryName}")
                    InfoPill("Format: ${parsedPhoneInfo.numberType}")
                    if (parsedPhoneInfo.normalizedNumber.isNotBlank()) {
                        InfoPill("Normalized: ${parsedPhoneInfo.normalizedNumber}")
                    }
                }
            }

            Button(
                onClick = onVerifyClick,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("verify_phone_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyberCyan,
                    contentColor = NavyMidnight
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = NavyMidnight,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Researching Public Sources...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verify Number", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick test:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AssistChip(
                    onClick = { onQuickNumberClick("1930") },
                    label = { Text("1930 (Cybercrime)") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = NavyElevated,
                        labelColor = SafeGreenText
                    )
                )
                AssistChip(
                    onClick = { onQuickNumberClick("1947") },
                    label = { Text("1947 (UIDAI)") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = NavyElevated,
                        labelColor = CyberCyan
                    )
                )
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = NavyElevated,
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PhoneVerificationResultCard(
    result: PhoneVerificationResult,
    stats: CommunityNumberStats,
    onReportClick: () -> Unit
) {
    val context = LocalContext.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("phone_verification_result_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClassificationBadge(classification = result.classification)
                Text(
                    text = "Confidence: ${result.confidenceLevel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan
                )
            }

            Column {
                Text(
                    text = result.associatedEntityName ?: result.entityType.label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${result.formatInfo.normalizedNumber} • ${result.formatInfo.countryName} (${result.formatInfo.numberType})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (result.notEnoughVerifiedInfo) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = NavyElevated,
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = stringResource(R.string.not_enough_verified_info),
                        style = MaterialTheme.typography.titleSmall,
                        color = CyberCyan,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Text(
                text = result.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Community Trust vs Official Separation
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = NavyDeep,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Community Signals (Unverified)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuspiciousYellowText
                        )
                        Text(
                            text = "${stats.totalReports} reports • ${stats.scamReportCount} flagged suspicious",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                    if (stats.totalReports > 0) {
                        Text(
                            text = "Trust ${stats.trustScore}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (stats.trustScore >= 60) SafeGreen else DangerRedText
                        )
                    }
                }
            }

            if (result.verifiedSources.isNotEmpty()) {
                VerifiedSourcesSection(sources = result.verifiedSources)
            }

            AccuracyDisclaimerBanner(
                text = "${result.aiAssessmentNote} Verified official directories are distinct from community reports."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (result.classification == com.example.data.model.PhoneClassification.OFFICIALLY_VERIFIED) {
                    Button(
                        onClick = {
                            openDialerWithNumber(context, result.formatInfo.normalizedNumber)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SafeGreen,
                            contentColor = NavyMidnight
                        )
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Dial Verified")
                    }
                }
                OutlinedButton(
                    onClick = onReportClick,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Submit Report", color = CyberCyan)
                }
            }
        }
    }
}

@Composable
private fun VerifiedSourcesSection(sources: List<VerifiedSource>) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Verification Sources",
            style = MaterialTheme.typography.titleSmall,
            color = CyberCyan
        )
        sources.forEach { source ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openExternalUrl(context, source.url) },
                shape = RoundedCornerShape(10.dp),
                color = NavyElevated,
                border = BorderStroke(
                    1.dp,
                    if (source.isOfficialGovDomain) SafeGreen.copy(alpha = 0.5f) else NavyBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (source.isOfficialGovDomain) Icons.Filled.Verified else Icons.Filled.Language,
                        contentDescription = null,
                        tint = if (source.isOfficialGovDomain) SafeGreen else CyberCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = source.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = source.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = CyberCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open source website",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GovDirectorySearchCard(
    govQuery: String,
    govStateFilter: String,
    isLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onStateChange: (String) -> Unit,
    onSearchOnline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_verified_badge),
                    contentDescription = "Official Government Seal",
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Official .gov.in Finder",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Central & State Police, Cybercrime, Banks, Electricity & Railways",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = govQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("e.g., Cybercrime, Maharashtra Police, BESCOM, SBI") },
                    leadingIcon = {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = SafeGreen)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SafeGreen,
                        unfocusedBorderColor = NavyBorder,
                        focusedContainerColor = NavyDeep,
                        unfocusedContainerColor = NavyDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gov_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(indianStates) { state ->
                        FilterChip(
                            selected = govStateFilter == state,
                            onClick = { onStateChange(state) },
                            label = { Text(state, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SafeGreenContainer,
                                selectedLabelColor = SafeGreenText
                            )
                        )
                    }
                }

                Button(
                    onClick = onSearchOnline,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("gov_live_search_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafeGreen,
                        contentColor = NavyMidnight
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = NavyMidnight,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Searching .gov.in Portals...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Search .gov.in Live", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GovernmentContactCard(contact: GovernmentContactResult) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(
            1.dp,
            if (contact.officialGovDomain) SafeGreen.copy(alpha = 0.45f) else NavyBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SafeGreenContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = null,
                            tint = SafeGreenText,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (contact.officialGovDomain) "OFFICIAL .GOV.IN" else "STATUTORY PORTAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = SafeGreenText
                        )
                    }
                }
                Text(
                    text = "Verified ${contact.verificationDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = contact.departmentName,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.phoneNumber,
                        style = MaterialTheme.typography.headlineSmall,
                        color = CyberCyan
                    )
                    Text(
                        text = "${contact.stateOrJurisdiction} • ${contact.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { openDialerWithNumber(context, contact.phoneNumber) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafeGreen,
                        contentColor = NavyMidnight
                    )
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Call ${contact.departmentName}", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openExternalUrl(context, contact.sourceWebsite) },
                shape = RoundedCornerShape(10.dp),
                color = NavyDeep,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SafeGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Source: ${contact.sourceWebsite}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open official website",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
