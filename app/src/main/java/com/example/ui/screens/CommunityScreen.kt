package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CommunityPhoneReport
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.CommunityReportCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.DangerRedText
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyMidnight
import com.example.ui.theme.NavySurface
import com.example.ui.theme.SafeGreenContainer
import com.example.ui.theme.SafeGreenText
import com.example.ui.viewmodel.UiState

private enum class CommunityFilter(val label: String) {
    ALL("All Reports"),
    SCAMS("Scam Alerts"),
    TRUSTED("Trusted / Verified")
}

@Composable
fun CommunityScreen(
    reportsState: UiState<List<CommunityPhoneReport>>,
    currentUserId: String,
    onOpenReportDialog: () -> Unit,
    onHelpful: (String) -> Unit,
    onUnhelpful: (String) -> Unit,
    onFlag: (String) -> Unit,
    onDelete: (String) -> Unit,
    onInspectNumber: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchFilter by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CommunityFilter.ALL) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Community Scam Reports",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Moderated caller experiences shared by verified users.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                AccuracyDisclaimerBanner(
                    text = "Community reports reflect individual experiences and never automatically establish that someone is a scammer. All submissions are screened for spam, PII leaks, and abuse."
                )
            }

            item {
                OutlinedTextField(
                    value = searchFilter,
                    onValueChange = { searchFilter = it },
                    placeholder = { Text("Filter by phone number or keyword...") },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = CyberCyan)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = NavyBorder,
                        focusedContainerColor = NavyDeep,
                        unfocusedContainerColor = NavyDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("community_search_input")
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommunityFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (filter) {
                                    CommunityFilter.SCAMS -> DangerRedContainer
                                    CommunityFilter.TRUSTED -> SafeGreenContainer
                                    CommunityFilter.ALL -> CyberCyan.copy(alpha = 0.2f)
                                },
                                selectedLabelColor = when (filter) {
                                    CommunityFilter.SCAMS -> DangerRedText
                                    CommunityFilter.TRUSTED -> SafeGreenText
                                    CommunityFilter.ALL -> CyberCyan
                                }
                            )
                        )
                    }
                }
            }

            when (reportsState) {
                is UiState.Loading, UiState.Idle -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CyberCyan)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = DangerRedContainer
                        ) {
                            Text(
                                text = reportsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DangerRedText,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val filtered = reportsState.data.filter { report ->
                        val matchesTab = when (activeFilter) {
                            CommunityFilter.ALL -> true
                            CommunityFilter.SCAMS -> report.scamReport
                            CommunityFilter.TRUSTED -> !report.scamReport
                        }
                        val q = searchFilter.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            report.normalizedNumber.lowercase().contains(q) ||
                            report.comment.lowercase().contains(q) ||
                            report.category.lowercase().contains(q)
                        matchesTab && matchesQuery
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = NavySurface,
                                border = BorderStroke(1.dp, NavyBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forum,
                                        contentDescription = null,
                                        tint = CyberCyan,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "No matching community reports",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tap the + button to report a suspicious call or share a verified helpline experience.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { report ->
                            CommunityReportCard(
                                report = report,
                                currentUserId = currentUserId,
                                onHelpful = { onHelpful(report.id) },
                                onUnhelpful = { onUnhelpful(report.id) },
                                onFlag = { onFlag(report.id) },
                                onDelete = { onDelete(report.id) },
                                onLookupNumber = onInspectNumber
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenReportDialog,
            containerColor = CyberCyan,
            contentColor = NavyMidnight,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_new_community_report")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Submit Report")
                Spacer(modifier = Modifier.width(6.dp))
                Text("Report", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
