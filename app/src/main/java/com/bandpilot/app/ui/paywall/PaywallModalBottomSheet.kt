package com.bandpilot.app.ui.paywall

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.BuildConfig
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotTextButton
import com.bandpilot.app.ui.components.LiquidGlassCard
import com.bandpilot.app.ui.theme.ieltsColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallModalBottomSheet(
    appContainer: AppContainer,
    onDismiss: () -> Unit
) {
    val viewModel: PaywallViewModel = viewModel(
        factory = PaywallViewModel.Factory(
            billingGateway = appContainer.billingGateway,
            preferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sound = LocalSoundFeedback.current

    LaunchedEffect(Unit) {
        sound.playPopupOpen()
    }

    ModalBottomSheet(
        onDismissRequest = {
            sound.playPopupDismiss()
            viewModel.clearMessage()
            onDismiss()
        },
        sheetState = sheetState,
        sheetMaxWidth = 540.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        PaywallSheetContent(
            state = state,
            onPurchase = {
                viewModel.onPurchaseClicked(activity) {
                    sound.playSuccess()
                    onDismiss()
                }
            },
            onRestore = {
                viewModel.onRestoreClicked {
                    sound.playSuccess()
                    onDismiss()
                }
            },
            onDebugTogglePass = {
                val enabling = !state.isDebugMockEnabled
                viewModel.onDebugTogglePurchase(enabling) {
                    sound.playSuccess()
                    onDismiss()
                }
            },
            onDebugSimulateRestore = {
                viewModel.onDebugSimulateRestore {
                    sound.playSuccess()
                    onDismiss()
                }
            },
            onDebugResetTrials = {
                sound.playTabChange()
                viewModel.onDebugResetTrials()
            },
            onDismiss = {
                sound.playPopupDismiss()
                onDismiss()
            }
        )
    }
}

@Composable
fun PaywallSheetContent(
    state: PaywallUiState,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onDebugTogglePass: () -> Unit,
    onDebugSimulateRestore: () -> Unit,
    onDebugResetTrials: () -> Unit,
    onDismiss: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                        Color.Transparent
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
                .testTag("paywall_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WorkspacePremium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "ONE-TIME EXAM PASS · NO SUBSCRIPTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = "Unlock Unlimited AI Mocks, Full Prompt Bank & Band 8+ Rewrites — One-Time Exam Pass (No Monthly Subscription).",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                PaywallBenefitRow("Unlimited Writing Task 1 & Task 2 timed simulations")
                PaywallBenefitRow("Unlimited Speaking Part 1, 2 & 3 voice mocks")
                PaywallBenefitRow("Full 30-prompt IELTS Academic bank + Band 8+ rewrites")
                PaywallBenefitRow("Lifetime Mistake Log & on-device progress tracking")
            }

            if (state.statusMessage != null) {
                Surface(
                    color = if (state.isError) ieltsColors.highlightGrammarBg else ieltsColors.highlightVocabBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.isError) ieltsColors.bandLow else ieltsColors.bandHigh,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            BandPilotButton(
                onClick = onPurchase,
                enabled = !state.isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("paywall_unlock_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (state.isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Processing…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(
                        text = "Unlock Exam Pass · ${state.productInfo.formattedPrice}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BandPilotTextButton(
                    onClick = onRestore,
                    enabled = !state.isProcessing,
                    modifier = Modifier.testTag("paywall_restore_btn")
                ) {
                    Text("Restore Purchases", color = MaterialTheme.colorScheme.onSurface)
                }
                BandPilotTextButton(onClick = onDismiss, enabled = !state.isProcessing) {
                    Text("Maybe Later", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (BuildConfig.DEBUG) {
                HorizontalDivider(color = ieltsColors.borderSubtle, thickness = 1.dp)
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DEBUG QA BILLING TOGGLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ieltsColors.bandMid
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BandPilotButton(
                                onClick = onDebugTogglePass,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("debug_mock_purchase_btn"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.isDebugMockEnabled) {
                                        ieltsColors.highlightVocabBg
                                    } else {
                                        ieltsColors.highlightCohesionBg
                                    },
                                    contentColor = if (state.isDebugMockEnabled) {
                                        ieltsColors.bandHigh
                                    } else {
                                        ieltsColors.bandMid
                                    }
                                )
                            ) {
                                Text(
                                    text = if (state.isDebugMockEnabled) "Disable Mock Pass" else "Mock Purchase",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            BandPilotButton(
                                onClick = onDebugSimulateRestore,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Text(
                                    text = "Mock Restore",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        BandPilotTextButton(
                            onClick = onDebugResetTrials,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Reset Free Mock Counters", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaywallBenefitRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.ieltsColors.bandHigh,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
