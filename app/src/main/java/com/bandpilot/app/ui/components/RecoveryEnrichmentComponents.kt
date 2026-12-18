package com.bandpilot.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.withTabularNums

private fun missingRecoveryMethodsLabel(entitlement: UserEntitlementState): String {
    val missing = buildList {
        if (!entitlement.emailVerified) add("Email")
        if (!entitlement.phoneVerified) add("Phone OTP")
        if (!entitlement.googleLinked) add("Google")
    }
    return when (missing.size) {
        0 -> "All 3 recovery & sync methods connected"
        1 -> "Link ${missing.first()} for complete account recovery"
        else -> "Link ${missing.dropLast(1).joinToString(", ")} or ${missing.last()} for instant recovery"
    }
}

private fun recoveryHealthTierLabel(percent: Int): String = when {
    percent >= 100 -> "100% Protected"
    percent >= 67 -> "$percent% Strong"
    percent > 0 -> "$percent% Basic"
    else -> "0% Unlinked"
}

/**
 * Non-intrusive, dismissible post-sign-in banner displayed on Summary when secondary
 * recovery or sync methods can still be linked.
 */
@Composable
fun RecoveryHealthBannerCard(
    entitlement: UserEntitlementState,
    onOpenSheet: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val sound = LocalSoundFeedback.current
    val healthPercent = entitlement.recoveryHealthPercent
    val progress by animateFloatAsState(
        targetValue = (healthPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "recovery_banner_progress"
    )

    val statusAccent = if (healthPercent >= 67) ieltsColors.bandHigh else ieltsColors.bandMid
    val statusWellColor = if (healthPercent >= 67) {
        ieltsColors.accentWellSurface
    } else {
        ieltsColors.secondaryButtonSurface
    }

    Surface(
        color = ieltsColors.authCardSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recovery_health_banner")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(statusWellColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = statusAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Account Recovery",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = statusWellColor,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = recoveryHealthTierLabel(healthPercent),
                                style = MaterialTheme.typography.labelSmall.withTabularNums(),
                                color = statusAccent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = missingRecoveryMethodsLabel(entitlement),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BandPilotIconButton(
                    onClick = {
                        sound.playPopupDismiss()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("recovery_banner_dismiss_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss recovery banner",
                        tint = ieltsColors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            RecoveryHealthProgressTrack(progress = progress)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${entitlement.linkedMethodsCount} of 3 methods active",
                    style = MaterialTheme.typography.labelSmall.withTabularNums(),
                    color = ieltsColors.textMuted
                )
                BandPilotButton(
                    onClick = {
                        sound.playPopupOpen()
                        onOpenSheet()
                    },
                    colors = recoveryPrimaryButtonColors(),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("recovery_banner_link_btn")
                ) {
                    Text(
                        text = "Link Backup",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Profile card presenting live Account Recovery Health and 1-tap access to secondary linking.
 */
@Composable
fun ProfileRecoveryHealthCard(
    entitlement: UserEntitlementState,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!entitlement.isSignedIn) return
    val ieltsColors = MaterialTheme.ieltsColors
    val sound = LocalSoundFeedback.current
    val healthPercent = entitlement.recoveryHealthPercent
    val progress by animateFloatAsState(
        targetValue = (healthPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "profile_recovery_progress"
    )

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val profileShieldWell = if (healthPercent >= 67) {
                        ieltsColors.accentWellSurface
                    } else {
                        ieltsColors.secondaryButtonSurface
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(profileShieldWell),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (healthPercent >= 67) ieltsColors.bandHigh else ieltsColors.bandMid,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Account Recovery Health",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${entitlement.linkedMethodsCount}/3 methods connected · ${recoveryHealthTierLabel(healthPercent)}",
                            style = MaterialTheme.typography.labelMedium.withTabularNums(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            RecoveryHealthProgressTrack(progress = progress)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecoveryMethodChip(
                    label = "Email",
                    connected = entitlement.emailVerified,
                    modifier = Modifier.weight(1f)
                )
                RecoveryMethodChip(
                    label = "Phone OTP",
                    connected = entitlement.phoneVerified,
                    modifier = Modifier.weight(1f)
                )
                RecoveryMethodChip(
                    label = "Google",
                    connected = entitlement.googleLinked,
                    modifier = Modifier.weight(1f)
                )
            }

            BandPilotButton(
                onClick = {
                    sound.playPopupOpen()
                    onOpenSheet()
                },
                colors = recoveryPrimaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_recovery_manage_btn"),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = if (entitlement.needsRecoveryEnrichment) {
                        "Link Backup Methods"
                    } else {
                        "View Recovery Status"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Dismissible Material 3 ModalBottomSheet offering 1-tap linking for secondary sign-in
 * and recovery methods (Verified Email, Phone OTP, Google Account) post-authentication.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryEnrichmentModalBottomSheet(
    appContainer: AppContainer,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val viewModel: RecoveryEnrichmentViewModel = viewModel(
        factory = RecoveryEnrichmentViewModel.Factory(
            sessionCoordinator = appContainer.sessionCoordinator,
            preferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val ieltsColors = MaterialTheme.ieltsColors
    val sound = LocalSoundFeedback.current

    var expandEmailLink by rememberSaveable { mutableStateOf(false) }
    var expandPhoneLink by rememberSaveable { mutableStateOf(false) }
    var emailInput by rememberSaveable(state.entitlement.signedInEmail) {
        mutableStateOf(state.entitlement.signedInEmail ?: "")
    }
    var emailOtpInput by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable(state.entitlement.phoneNumber) {
        mutableStateOf(state.entitlement.phoneNumber ?: "")
    }
    var phoneOtpInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.emailChallenge?.challengeId, state.emailChallenge?.devPreviewCode) {
        val code = state.emailChallenge?.devPreviewCode
        if (!code.isNullOrBlank()) {
            emailOtpInput = code
        }
    }

    LaunchedEffect(state.phoneChallenge?.challengeId, state.phoneChallenge?.devPreviewCode) {
        val code = state.phoneChallenge?.devPreviewCode
        if (!code.isNullOrBlank()) {
            phoneOtpInput = code
        }
    }

    LaunchedEffect(state.infoMessage) {
        val msg = state.infoMessage ?: return@LaunchedEffect
        if (state.entitlement.linkedMethodsCount >= 3) {
            onShowMessage(msg)
        }
    }

    val healthPercent = state.entitlement.recoveryHealthPercent
    val progress by animateFloatAsState(
        targetValue = (healthPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "sheet_recovery_progress"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ieltsColors.authCardSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("recovery_enrichment_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val sheetShieldWell = if (healthPercent >= 67) {
                        ieltsColors.accentWellSurface
                    } else {
                        ieltsColors.secondaryButtonSurface
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(sheetShieldWell),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (healthPercent >= 67) ieltsColors.bandHigh else ieltsColors.bandMid,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Account Recovery & Sync",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Recovery Health: ${recoveryHealthTierLabel(healthPercent)}",
                            style = MaterialTheme.typography.labelMedium.withTabularNums(),
                            color = if (healthPercent >= 67) ieltsColors.bandHigh else ieltsColors.bandMid
                        )
                    }
                }
                BandPilotIconButton(
                    onClick = {
                        sound.playPopupDismiss()
                        onDismiss()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close recovery sheet",
                        tint = ieltsColors.textMuted
                    )
                }
            }

            RecoveryHealthProgressTrack(progress = progress)

            Text(
                text = "Your account is active. Connecting additional sign-in methods keeps your band scores, mocks, and awards protected if you change devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val errorMsg = state.errorMessage
            if (errorMsg != null) {
                Surface(
                    color = ieltsColors.highlightGrammarBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = ieltsColors.bandLow,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val infoMsg = state.infoMessage
            if (infoMsg != null) {
                Surface(
                    color = ieltsColors.highlightVocabBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = infoMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = ieltsColors.bandHigh,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 1. Google Account 1-Tap Link
            RecoveryMethodItemCard(
                icon = Icons.Outlined.AccountCircle,
                title = "Google Account",
                subtitle = if (state.entitlement.googleLinked) {
                    "Connected for 1-tap cross-device sign-in"
                } else {
                    "Link your Google account in one tap"
                },
                connected = state.entitlement.googleLinked,
                actionLabel = if (state.isLaunchingGoogle) "Opening…" else "Link Google",
                actionEnabled = !state.isLaunchingGoogle,
                onActionClick = {
                    sound.playPopupOpen()
                    viewModel.launchGoogleLink { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            onShowMessage("No browser available to open Google sign-in.")
                        }
                    }
                },
                testTag = "recovery_link_google_btn"
            )

            // 2. Email Verification Link
            RecoveryMethodItemCard(
                icon = Icons.Outlined.Email,
                title = "Verified Email",
                subtitle = when {
                    state.entitlement.emailVerified -> state.entitlement.signedInEmail ?: "Email verified"
                    !state.entitlement.signedInEmail.isNullOrBlank() -> "Verify ${state.entitlement.signedInEmail}"
                    else -> "Add & verify a recovery email address"
                },
                connected = state.entitlement.emailVerified,
                actionLabel = if (expandEmailLink) "Hide" else "Link Email",
                actionEnabled = true,
                onActionClick = { expandEmailLink = !expandEmailLink },
                testTag = "recovery_link_email_btn"
            ) {
                AnimatedVisibility(visible = expandEmailLink && !state.entitlement.emailVerified) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Email Address") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(12.dp),
                            colors = recoveryTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (state.emailChallenge == null) {
                            BandPilotButton(
                                onClick = { viewModel.sendEmailLinkOtp(emailInput) },
                                enabled = !state.isSendingEmail && emailInput.contains("@"),
                                colors = recoveryPrimaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(if (state.isSendingEmail) "Sending…" else "Send Verification Code")
                            }
                        } else {
                            state.emailChallenge?.devPreviewCode?.let { previewCode ->
                                Text(
                                    text = "Dev preview code: $previewCode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ieltsColors.aiGlow
                                )
                            }
                            OutlinedTextField(
                                value = emailOtpInput,
                                onValueChange = { emailOtpInput = it.take(6) },
                                label = { Text("6-Digit Email Code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                colors = recoveryTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            BandPilotButton(
                                onClick = { viewModel.verifyEmailLinkOtp(emailOtpInput) },
                                enabled = !state.isVerifyingEmail && emailOtpInput.length == 6,
                                colors = recoveryPrimaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(if (state.isVerifyingEmail) "Verifying…" else "Verify & Link Email")
                            }
                        }
                    }
                }
            }

            // 3. Phone OTP Link
            RecoveryMethodItemCard(
                icon = Icons.Outlined.PhoneAndroid,
                title = "Phone Number (SMS OTP)",
                subtitle = if (state.entitlement.phoneVerified) {
                    state.entitlement.phoneNumber ?: "Phone verified"
                } else {
                    "Add a mobile number for SMS recovery & sign-in"
                },
                connected = state.entitlement.phoneVerified,
                actionLabel = if (expandPhoneLink) "Hide" else "Link Phone",
                actionEnabled = true,
                onActionClick = { expandPhoneLink = !expandPhoneLink },
                testTag = "recovery_link_phone_btn"
            ) {
                AnimatedVisibility(visible = expandPhoneLink && !state.entitlement.phoneVerified) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("Phone Number (E.164)") },
                            placeholder = { Text("e.g. +14155550199") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            colors = recoveryTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (state.phoneChallenge == null) {
                            BandPilotButton(
                                onClick = { viewModel.sendPhoneLinkOtp(phoneInput) },
                                enabled = !state.isSendingPhone && phoneInput.trim().length >= 8,
                                colors = recoveryPrimaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(if (state.isSendingPhone) "Sending…" else "Send SMS OTP")
                            }
                        } else {
                            state.phoneChallenge?.devPreviewCode?.let { previewCode ->
                                Text(
                                    text = "Dev SMS preview code: $previewCode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ieltsColors.aiGlow
                                )
                            }
                            OutlinedTextField(
                                value = phoneOtpInput,
                                onValueChange = { phoneOtpInput = it.take(6) },
                                label = { Text("6-Digit SMS Code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                colors = recoveryTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            BandPilotButton(
                                onClick = { viewModel.verifyPhoneLinkOtp(phoneInput, phoneOtpInput) },
                                enabled = !state.isVerifyingPhone && phoneOtpInput.length == 6,
                                colors = recoveryPrimaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(if (state.isVerifyingPhone) "Verifying…" else "Verify & Link Phone")
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.entitlement.needsRecoveryEnrichment && !state.entitlement.recoveryPromptDismissed) {
                    BandPilotTextButton(
                        onClick = {
                            sound.playPopupDismiss()
                            viewModel.dismissBannerForever()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Hide Banner",
                            color = ieltsColors.textMuted
                        )
                    }
                }
                BandPilotOutlinedButton(
                    onClick = {
                        sound.playPopupDismiss()
                        onDismiss()
                    },
                    border = null,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ieltsColors.secondaryButtonSurface,
                        contentColor = ieltsColors.secondaryButtonContent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(if (state.entitlement.needsRecoveryEnrichment) "Maybe Later" else "Done")
                }
            }
        }
    }
}

@Composable
private fun RecoveryHealthProgressTrack(progress: Float) {
    val ieltsColors = MaterialTheme.ieltsColors
    val fillColors = if (progress >= 0.66f) {
        listOf(ieltsColors.bandHigh.copy(alpha = 0.85f), ieltsColors.dockActiveLime)
    } else {
        listOf(ieltsColors.bandMid.copy(alpha = 0.88f), ieltsColors.bandHigh)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(ieltsColors.progressTrackSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0.06f, 1f))
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(brush = Brush.horizontalGradient(colors = fillColors))
        )
    }
}

@Composable
private fun RecoveryMethodChip(
    label: String,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (connected) ieltsColors.accentWellSurface else ieltsColors.authTrackSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (connected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = ieltsColors.bandHigh,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (connected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (connected) ieltsColors.bandHigh else ieltsColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecoveryMethodItemCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    connected: Boolean,
    actionLabel: String,
    actionEnabled: Boolean,
    onActionClick: () -> Unit,
    testTag: String,
    expandedContent: @Composable () -> Unit = {}
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Surface(
        color = ieltsColors.authTrackSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (connected) ieltsColors.accentWellSurface
                            else ieltsColors.secondaryButtonSurface
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (connected) ieltsColors.bandHigh else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (connected) {
                    Surface(
                        color = ieltsColors.accentWellSurface,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = ieltsColors.bandHigh,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Linked",
                                style = MaterialTheme.typography.labelSmall,
                                color = ieltsColors.bandHigh,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    BandPilotButton(
                        onClick = onActionClick,
                        enabled = actionEnabled,
                        colors = recoveryPrimaryButtonColors(),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag(testTag)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
            expandedContent()
        }
    }
}

@Composable
private fun recoveryPrimaryButtonColors() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.ieltsColors.tactileButtonSurface,
    contentColor = MaterialTheme.ieltsColors.tactileButtonContent,
    disabledContainerColor = MaterialTheme.ieltsColors.tactileButtonSurface.copy(alpha = 0.45f),
    disabledContentColor = MaterialTheme.ieltsColors.textMuted
)

@Composable
private fun recoveryTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.ieltsColors.bandHigh.copy(alpha = 0.55f),
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = MaterialTheme.ieltsColors.authCardSurface,
    unfocusedContainerColor = MaterialTheme.ieltsColors.authCardSurface,
    cursorColor = MaterialTheme.ieltsColors.bandHigh
)
