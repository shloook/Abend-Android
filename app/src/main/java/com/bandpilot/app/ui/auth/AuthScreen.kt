package com.bandpilot.app.ui.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.BandPilotBrandMark
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotOutlinedButton
import com.bandpilot.app.ui.components.BandPilotTextButton
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec

@Composable
fun AuthRoute(
    appContainer: AppContainer
) {
    val viewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(
            sessionCoordinator = appContainer.sessionCoordinator,
            preferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AuthScreen(
        state = state,
        onSelectTab = viewModel::selectTab,
        onSelectEmailMode = viewModel::selectEmailMode,
        onSubmitEmailAuth = viewModel::submitEmailAuth,
        onLaunchGoogleOAuth = {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(viewModel.googleOAuthStartUrl()))
                context.startActivity(intent)
            }
        },
        onStartPhoneLogin = viewModel::startPhoneLogin,
        onVerifyPhoneLogin = viewModel::verifyPhoneLogin,
        onResendEmailOtp = viewModel::resendEmailOtp,
        onVerifyEmailOtp = viewModel::verifyEmailOtp,
        onSendPhoneMfaOtp = viewModel::sendPhoneMfaOtp,
        onVerifyPhoneMfaOtp = viewModel::verifyPhoneMfaOtp,
        onSwitchAccount = viewModel::switchAccount
    )
}

@Composable
fun AuthScreen(
    state: AuthUiState,
    onSelectTab: (AuthPrimaryTab) -> Unit,
    onSelectEmailMode: (EmailAuthMode) -> Unit,
    onSubmitEmailAuth: (name: String, email: String, password: String) -> Unit,
    onLaunchGoogleOAuth: () -> Unit,
    onStartPhoneLogin: (phone: String) -> Unit,
    onVerifyPhoneLogin: (phone: String, code: String) -> Unit,
    onResendEmailOtp: () -> Unit,
    onVerifyEmailOtp: (code: String) -> Unit,
    onSendPhoneMfaOtp: (phone: String?) -> Unit,
    onVerifyPhoneMfaOtp: (phone: String?, code: String) -> Unit,
    onSwitchAccount: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val activeStep = state.activeMfaStep

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = windowSpec.horizontalPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthHeroHeader(
                isMfaPending = activeStep != null,
                emailVerified = state.entitlement.emailVerified,
                phoneVerified = state.entitlement.phoneVerified
            )

            val errorText = state.errorMessage
            if (errorText != null) {
                Surface(
                    color = ieltsColors.highlightGrammarBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ieltsColors.bandLow,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            val infoText = state.infoMessage
            if (infoText != null) {
                Surface(
                    color = ieltsColors.highlightVocabBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = infoText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ieltsColors.bandHigh,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (activeStep != null) {
                MfaVerificationCard(
                    step = activeStep,
                    state = state,
                    onResendEmailOtp = onResendEmailOtp,
                    onVerifyEmailOtp = onVerifyEmailOtp,
                    onSendPhoneMfaOtp = onSendPhoneMfaOtp,
                    onVerifyPhoneMfaOtp = onVerifyPhoneMfaOtp,
                    onSwitchAccount = onSwitchAccount
                )
            } else {
                PrimarySignInCard(
                    state = state,
                    onSelectTab = onSelectTab,
                    onSelectEmailMode = onSelectEmailMode,
                    onSubmitEmailAuth = onSubmitEmailAuth,
                    onLaunchGoogleOAuth = onLaunchGoogleOAuth,
                    onStartPhoneLogin = onStartPhoneLogin,
                    onVerifyPhoneLogin = onVerifyPhoneLogin
                )
            }
        }
    }
}

@Composable
private fun AuthHeroHeader(
    isMfaPending: Boolean,
    emailVerified: Boolean,
    phoneVerified: Boolean
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = ieltsColors.authCardSurface,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                BandPilotBrandMark(size = 38.dp)
            }
        }

        Text(
            text = "Abend",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (isMfaPending) {
                "Enter your verification code to activate your Abend workspace"
            } else {
                "Pick one method below — only one is required to enter"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (isMfaPending) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerificationPill(
                    label = if (emailVerified) "Email Verified" else "Email Pending",
                    verified = emailVerified
                )
                if (phoneVerified) {
                    VerificationPill(
                        label = "Phone Linked",
                        verified = true
                    )
                }
            }
        }
    }
}

@Composable
private fun VerificationPill(
    label: String,
    verified: Boolean
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (verified) ieltsColors.accentWellSurface else ieltsColors.authTrackSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (verified) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (verified) ieltsColors.bandHigh else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (verified) ieltsColors.bandHigh else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class AuthSegmentOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

/**
 * Borderless flat dark pill-style animated sliding segmented control with a
 * spring-damped curvy black active thumb and horizontal swipe/tap selection.
 */
@Composable
private fun <T> SlidingPillSegmentedControl(
    options: List<AuthSegmentOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val sound = LocalSoundFeedback.current
    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val count = options.size.coerceAtLeast(1)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ieltsColors.authTrackSurface,
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / count
            val density = LocalDensity.current
            val segmentWidthPx = with(density) { segmentWidth.toPx() }.coerceAtLeast(1f)
            var dragIndexOverride by remember { mutableFloatStateOf(-1f) }
            val currentIndexFloat = if (dragIndexOverride >= 0f) dragIndexOverride else selectedIndex.toFloat()

            val targetThumbOffset = segmentWidth * currentIndexFloat.coerceIn(0f, (count - 1).toFloat())
            val animatedOffset by animateDpAsState(
                targetValue = targetThumbOffset,
                animationSpec = if (dragIndexOverride >= 0f) {
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
                } else {
                    spring(dampingRatio = 0.86f, stiffness = 340f)
                },
                label = "auth_segmented_thumb_offset"
            )

            // Curvy pure-black sliding pill thumb with no border or reflection.
            Box(
                modifier = Modifier
                    .offset(x = animatedOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(ieltsColors.authThumbSurface)
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(options, selectedIndex, segmentWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragIndexOverride = (offset.x / segmentWidthPx - 0.5f)
                                    .coerceIn(0f, (count - 1).toFloat())
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val next = (if (dragIndexOverride >= 0f) dragIndexOverride else selectedIndex.toFloat()) +
                                    (dragAmount / segmentWidthPx)
                                dragIndexOverride = next.coerceIn(0f, (count - 1).toFloat())
                            },
                            onDragEnd = {
                                val snapped = kotlin.math.round(dragIndexOverride)
                                    .toInt()
                                    .coerceIn(0, count - 1)
                                dragIndexOverride = -1f
                                val picked = options[snapped].value
                                if (picked != selectedValue) {
                                    sound.playTabChange()
                                    currentOnSelect(picked)
                                }
                            },
                            onDragCancel = {
                                dragIndexOverride = -1f
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { idx, option ->
                    val isSelected = idx == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onBackground else ieltsColors.textMuted,
                        animationSpec = tween(durationMillis = 180),
                        label = "segment_text_color_$idx"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) ieltsColors.dockActiveLime else ieltsColors.textMuted,
                        animationSpec = tween(durationMillis = 180),
                        label = "segment_icon_color_$idx"
                    )
                    val itemInteraction = remember(option.label) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .let { mod ->
                                val tag = option.testTag
                                if (tag != null) mod.testTag(tag) else mod
                            }
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null
                            ) {
                                if (!isSelected) {
                                    sound.playTabChange()
                                    onSelect(option.value)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            if (option.icon != null) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimarySignInCard(
    state: AuthUiState,
    onSelectTab: (AuthPrimaryTab) -> Unit,
    onSelectEmailMode: (EmailAuthMode) -> Unit,
    onSubmitEmailAuth: (String, String, String) -> Unit,
    onLaunchGoogleOAuth: () -> Unit,
    onStartPhoneLogin: (String) -> Unit,
    onVerifyPhoneLogin: (String, String) -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var phoneOtp by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.activeChallenge?.challengeId, state.activeChallenge?.devPreviewCode) {
        val code = state.activeChallenge?.devPreviewCode
        if (!code.isNullOrBlank() && state.selectedTab == AuthPrimaryTab.PHONE) {
            phoneOtp = code
        }
    }

    Surface(
        color = ieltsColors.authCardSurface,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ieltsColors.bandHigh)
                    )
                    Text(
                        text = "Only one sign-in method required to enter",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                SlidingPillSegmentedControl(
                    options = listOf(
                        AuthSegmentOption(
                            value = AuthPrimaryTab.EMAIL,
                            label = "Email",
                            icon = Icons.Outlined.Email,
                            testTag = "auth_tab_email"
                        ),
                        AuthSegmentOption(
                            value = AuthPrimaryTab.GOOGLE,
                            label = "Google",
                            icon = Icons.Outlined.AccountCircle,
                            testTag = "auth_tab_google"
                        ),
                        AuthSegmentOption(
                            value = AuthPrimaryTab.PHONE,
                            label = "Phone OTP",
                            icon = Icons.Outlined.PhoneAndroid,
                            testTag = "auth_tab_phone"
                        )
                    ),
                    selectedValue = state.selectedTab,
                    onSelect = onSelectTab,
                    modifier = Modifier.testTag("auth_method_sliding_switcher")
                )
            }

            AnimatedContent(
                targetState = state.selectedTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val slideIn = slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { width -> if (forward) width / 5 else -width / 5 } + fadeIn(tween(180))
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(150)
                    ) { width -> if (forward) -width / 6 else width / 6 } + fadeOut(tween(140))
                    (slideIn togetherWith slideOut).using(SizeTransform(clip = false))
                },
                label = "auth_method_content_transition"
            ) { tab ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (tab) {
                        AuthPrimaryTab.EMAIL -> {
                            SlidingPillSegmentedControl(
                                options = listOf(
                                    AuthSegmentOption(
                                        value = EmailAuthMode.SIGN_IN,
                                        label = "Sign In"
                                    ),
                                    AuthSegmentOption(
                                        value = EmailAuthMode.REGISTER,
                                        label = "Create Account",
                                        testTag = "auth_mode_register"
                                    )
                                ),
                                selectedValue = state.emailMode,
                                onSelect = onSelectEmailMode,
                                height = 44.dp
                            )

                            if (state.emailMode == EmailAuthMode.REGISTER) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = authTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_name_field")
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email Address") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                                shape = RoundedCornerShape(14.dp),
                                colors = authTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_field")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                shape = RoundedCornerShape(14.dp),
                                colors = authTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_field")
                            )

                            BandPilotButton(
                                onClick = { onSubmitEmailAuth(fullName, email, password) },
                                enabled = !state.isLoading,
                                colors = authPrimaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("auth_submit_btn"),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = ieltsColors.tactileButtonContent
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    text = if (state.emailMode == EmailAuthMode.REGISTER) {
                                        "Create Account & Verify Email"
                                    } else {
                                        "Sign In to Abend"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AuthPrimaryTab.GOOGLE -> {
                            Surface(
                                color = ieltsColors.authTrackSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "One-Tap Google Sign-In",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "All OAuth credentials remain secured on the Abend server. Continue directly into your workspace with your persistent Auth UID.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            BandPilotButton(
                                onClick = onLaunchGoogleOAuth,
                                enabled = !state.isLoading,
                                colors = authPrimaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("auth_google_btn"),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Continue with Google",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AuthPrimaryTab.PHONE -> {
                            Surface(
                                color = ieltsColors.authTrackSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Sign in or register directly with your phone number — one SMS code unlocks your Abend workspace.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }

                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Phone Number (E.164)") },
                                placeholder = { Text("e.g. +14155550199") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                leadingIcon = { Icon(Icons.Outlined.PhoneAndroid, contentDescription = null) },
                                shape = RoundedCornerShape(14.dp),
                                colors = authTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_phone_field")
                            )

                            if (!state.phoneLoginChallengeSent) {
                                BandPilotButton(
                                    onClick = { onStartPhoneLogin(phone) },
                                    enabled = !state.isLoading,
                                    colors = authPrimaryButtonColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_send_otp_btn"),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Send SMS OTP",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                DevOtpPreviewBadge(code = state.activeChallenge?.devPreviewCode)
                                OutlinedTextField(
                                    value = phoneOtp,
                                    onValueChange = { phoneOtp = it.take(6) },
                                    label = { Text("6-Digit SMS OTP Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = authTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_otp_field")
                                )
                                BandPilotButton(
                                    onClick = { onVerifyPhoneLogin(phone, phoneOtp) },
                                    enabled = !state.isLoading && phoneOtp.length == 6,
                                    colors = authPrimaryButtonColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_verify_otp_btn"),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Verify & Unlock Abend",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                BandPilotTextButton(
                                    onClick = { onStartPhoneLogin(phone) },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        text = "Resend SMS Code",
                                        color = ieltsColors.bandHigh
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MfaVerificationCard(
    step: NextAuthStepDto,
    state: AuthUiState,
    onResendEmailOtp: () -> Unit,
    onVerifyEmailOtp: (String) -> Unit,
    onSendPhoneMfaOtp: (String?) -> Unit,
    onVerifyPhoneMfaOtp: (String?, String) -> Unit,
    onSwitchAccount: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val isEmailStep = step == NextAuthStepDto.VERIFY_EMAIL || step == NextAuthStepDto.VERIFY_EMAIL_MFA
    var otpCode by rememberSaveable(step) { mutableStateOf("") }
    var phoneInput by rememberSaveable(state.entitlement.phoneNumber) {
        mutableStateOf(state.entitlement.phoneNumber ?: "")
    }
    val hasPhoneChallenge = !isEmailStep &&
        (state.activeChallenge?.destination != null || step == NextAuthStepDto.VERIFY_PHONE_OTP)

    LaunchedEffect(state.activeChallenge?.challengeId, state.activeChallenge?.devPreviewCode) {
        val code = state.activeChallenge?.devPreviewCode
        if (!code.isNullOrBlank()) {
            otpCode = code
        }
    }

    Surface(
        color = ieltsColors.authCardSurface,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isEmailStep) Icons.Outlined.MarkEmailRead else Icons.Outlined.PhoneAndroid,
                    contentDescription = null,
                    tint = ieltsColors.bandHigh
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (step) {
                            NextAuthStepDto.VERIFY_EMAIL -> "Verify Your Email Address"
                            NextAuthStepDto.VERIFY_EMAIL_MFA -> "Email MFA Confirmation"
                            NextAuthStepDto.ENROLL_PHONE_OTP -> "Link Phone Number (MFA)"
                            NextAuthStepDto.VERIFY_PHONE_OTP, NextAuthStepDto.NONE -> "Phone SMS MFA Check"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Account UID: ${state.entitlement.authUid ?: "pending"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isEmailStep) {
                Text(
                    text = "Enter the 6-digit verification code sent to ${
                        state.activeChallenge?.destination ?: state.entitlement.signedInEmail ?: "your email"
                    }.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DevOtpPreviewBadge(code = state.activeChallenge?.devPreviewCode)

                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { otpCode = it.take(6) },
                    label = { Text("6-Digit Email Code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = authTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_otp_field")
                )

                BandPilotButton(
                    onClick = { onVerifyEmailOtp(otpCode) },
                    enabled = !state.isLoading && otpCode.length == 6,
                    colors = authPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("auth_verify_otp_btn"),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        "Verify Email Code",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                BandPilotOutlinedButton(
                    onClick = onResendEmailOtp,
                    enabled = !state.isLoading,
                    colors = authSecondaryButtonColors(),
                    border = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Resend Email Code")
                }
            } else {
                Text(
                    text = if (step == NextAuthStepDto.ENROLL_PHONE_OTP) {
                        "Link & verify your phone number via SMS OTP so you can restore data seamlessly on any device."
                    } else {
                        "Enter the 6-digit SMS OTP sent to ${
                            state.activeChallenge?.destination ?: state.entitlement.phoneNumber ?: "your phone"
                        }."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (step == NextAuthStepDto.ENROLL_PHONE_OTP) {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone Number (E.164)") },
                        placeholder = { Text("e.g. +14155550199") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_phone_field")
                    )

                    BandPilotOutlinedButton(
                        onClick = { onSendPhoneMfaOtp(phoneInput) },
                        enabled = !state.isLoading,
                        colors = authSecondaryButtonColors(),
                        border = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("auth_send_otp_btn"),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            if (state.activeChallenge == null) "Send SMS OTP" else "Resend SMS OTP"
                        )
                    }
                }

                if (hasPhoneChallenge || state.activeChallenge != null) {
                    DevOtpPreviewBadge(code = state.activeChallenge?.devPreviewCode)
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.take(6) },
                        label = { Text("6-Digit SMS OTP Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_otp_field")
                    )
                    BandPilotButton(
                        onClick = { onVerifyPhoneMfaOtp(phoneInput, otpCode) },
                        enabled = !state.isLoading && otpCode.length == 6,
                        colors = authPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_verify_otp_btn"),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            "Verify & Unlock Abend",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (step == NextAuthStepDto.VERIFY_PHONE_OTP) {
                        BandPilotTextButton(
                            onClick = { onSendPhoneMfaOtp(null) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                "Resend SMS OTP",
                                color = ieltsColors.bandHigh
                            )
                        }
                    }
                }
            }

            BandPilotTextButton(
                onClick = onSwitchAccount,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Use a different account",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DevOtpPreviewBadge(code: String?) {
    if (code.isNullOrBlank()) return
    val ieltsColors = MaterialTheme.ieltsColors
    Surface(
        color = ieltsColors.authTrackSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_dev_code_chip")
    ) {
        Text(
            text = "Local Dev BFF OTP Code: $code",
            style = MaterialTheme.typography.labelMedium,
            color = ieltsColors.aiGlow,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun authPrimaryButtonColors() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.ieltsColors.tactileButtonSurface,
    contentColor = MaterialTheme.ieltsColors.tactileButtonContent,
    disabledContainerColor = MaterialTheme.ieltsColors.tactileButtonSurface.copy(alpha = 0.45f),
    disabledContentColor = MaterialTheme.ieltsColors.textMuted
)

@Composable
private fun authSecondaryButtonColors() = ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.ieltsColors.authTrackSurface,
    contentColor = MaterialTheme.colorScheme.onSurface
)

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.ieltsColors.bandHigh.copy(alpha = 0.55f),
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = MaterialTheme.ieltsColors.authTrackSurface,
    unfocusedContainerColor = MaterialTheme.ieltsColors.authTrackSurface,
    cursorColor = MaterialTheme.ieltsColors.bandHigh
)
