package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MessageRiskLevel
import com.example.data.model.MessageScanResult
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.RiskLevelBadge
import com.example.ui.components.RiskScoreGauge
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
import com.example.ui.theme.SuspiciousYellow
import com.example.ui.theme.SuspiciousYellowText
import com.example.ui.viewmodel.UiState

@Composable
fun MessageScanScreen(
    messageInput: String,
    scanProgress: Int,
    scanState: UiState<MessageScanResult>,
    saveHistoryConsent: Boolean,
    onMessageChange: (String) -> Unit,
    onAnalyzeClick: () -> Unit,
    onToggleSaveHistory: (Boolean) -> Unit,
    isGuestMode: Boolean = false,
    guestScansRemaining: Int? = null,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "AI Message Scam Detector",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Paste any SMS, WhatsApp text, email, or payment request to detect phishing, OTP traps, and impersonation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isGuestMode && guestScansRemaining != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SuspiciousYellow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SuspiciousYellow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Guest Mode: $guestScansRemaining / 3 scans remaining",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuspiciousYellowText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = NavySurface),
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = onMessageChange,
                        placeholder = {
                            Text("Paste suspicious SMS, WhatsApp, or email content here...")
                        },
                        minLines = 5,
                        maxLines = 10,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = NavyBorder,
                            focusedContainerColor = NavyDeep,
                            unfocusedContainerColor = NavyDeep
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("message_scan_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = {
                                    val clip = clipboard.getText()?.text
                                    if (!clip.isNullOrBlank()) {
                                        onMessageChange(clip)
                                    }
                                },
                                label = { Text("Paste") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = NavyElevated,
                                    labelColor = Color.White,
                                    leadingIconContentColor = CyberCyan
                                )
                            )
                            if (messageInput.isNotEmpty()) {
                                AssistChip(
                                    onClick = { onMessageChange("") },
                                    label = { Text("Clear") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Clear,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }

                        Text(
                            text = "${messageInput.length} chars",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGuestMode) {
                                "History saving requires Google Sign-In"
                            } else {
                                "Save redacted summary to private history"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = if (isGuestMode) false else saveHistoryConsent,
                            onCheckedChange = onToggleSaveHistory,
                            enabled = !isGuestMode
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onAnalyzeClick,
                        enabled = scanState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("analyze_message_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyberCyan,
                            contentColor = NavyMidnight
                        )
                    ) {
                        if (scanState is UiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = NavyMidnight,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Analyzing with Gemini AI...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.ManageSearch, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyze Message", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (scanState is UiState.Loading) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (scanProgress / 100f).coerceIn(0.1f, 0.95f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = CyberCyan,
                            trackColor = NavyBorder
                        )
                    }
                }
            }
        }

        // Quick sample prompt pills for instant user testing
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Try sample:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        onMessageChange(
                            "ALERT: Your SBI YONO account is blocked today due to pending PAN KYC. Update immediately at http://sbi-kyc-verify-now.xyz/login or ₹49,999 will be frozen."
                        )
                    }
                ) {
                    Text("KYC Phishing", color = DangerRedText, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = {
                        onMessageChange(
                            "Your electricity bill receipt #84920 for May has been recorded. View details on the official portal."
                        )
                    }
                ) {
                    Text("Benign Notice", color = SafeGreen, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        item {
            AnimatedVisibility(visible = scanState is UiState.Error) {
                val err = (scanState as? UiState.Error)?.message.orEmpty()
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

        if (scanState is UiState.Success) {
            val result = scanState.data
            item {
                MessageResultCard(result = result)
            }
        }
    }
}

@Composable
private fun MessageResultCard(result: MessageScanResult) {
    val borderColor = when (result.riskLevel) {
        MessageRiskLevel.SAFE -> SafeGreen
        MessageRiskLevel.SUSPICIOUS -> SuspiciousYellow
        MessageRiskLevel.HIGH_RISK -> DangerRed
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("message_scan_result_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    RiskLevelBadge(riskLevel = result.riskLevel)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = result.scamType,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                }
                RiskScoreGauge(
                    score = result.riskScore,
                    riskLevel = result.riskLevel,
                    modifier = Modifier.size(118.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Why This Matters",
                    style = MaterialTheme.typography.titleSmall,
                    color = CyberCyan
                )
                Text(
                    text = result.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (result.suspiciousIndicators.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Highlighted Triggers & Links",
                        style = MaterialTheme.typography.titleSmall,
                        color = SuspiciousYellowText
                    )
                    result.suspiciousIndicators.forEach { indicator ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = NavyElevated,
                            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = borderColor,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "\"${indicator.snippet}\" • ${indicator.category}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                    if (indicator.reason.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = indicator.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Recommended Next Steps",
                    style = MaterialTheme.typography.titleSmall,
                    color = SafeGreen
                )
                result.recommendedActions.forEach { step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = SafeGreen,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            AccuracyDisclaimerBanner(text = result.confidenceNote)
        }
    }
}
