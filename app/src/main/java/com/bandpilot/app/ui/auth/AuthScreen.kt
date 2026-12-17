package com.bandpilot.app.ui.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.di.AppContainer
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
                .padding(top = 24.dp, bottom = 32.dp),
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
                    border = BorderStroke(1.dp, ieltsColors.bandLow.copy(alpha = 0.4f)),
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
                    border = BorderStroke(1.dp, ieltsColors.bandHigh.copy(alpha = 0.35f)),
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
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            ieltsColors.aiGlow.copy(alpha = 0.25f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ieltsColors.borderSubtle),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isMfaPending) Icons.Outlined.Security else Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Text(
            text = "BandPilot",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (isMfaPending) {
                "Complete 2-step MFA verification to unlock Writing, Speaking & saved band history"
            } else {
                "Sign in with Google, Email, or Phone OTP to sync your band scores, mocks & awards"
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
                VerificationPill(
                    label = if (phoneVerified) "Phone Verified" else "Phone Pending",
                    verified = phoneVerified
                )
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
        color = if (verified) ieltsColors.highlightVocabBg else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (verified) ieltsColors.bandHigh.copy(alpha = 0.45f) else ieltsColors.borderSubtle
        )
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
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ieltsColors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    AuthPrimaryTab.EMAIL to "Email",
                    AuthPrimaryTab.GOOGLE to "Google",
                    AuthPrimaryTab.PHONE to "Phone OTP"
                )
                tabs.forEachIndexed { idx, (tab, title) ->
                    SegmentedButton(
                        selected = state.selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("auth_tab_${tab.name.lowercase()}")
                    ) {
                        Text(title, maxLines = 1)
                    }
                }
            }

            when (state.selectedTab) {
                AuthPrimaryTab.EMAIL -> {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.emailMode == EmailAuthMode.SIGN_IN,
                            onClick = { onSelectEmailMode(EmailAuthMode.SIGN_IN) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) {
                            Text("Sign In")
                        }
                        SegmentedButton(
                            selected = state.emailMode == EmailAuthMode.REGISTER,
                            onClick = { onSelectEmailMode(EmailAuthMode.REGISTER) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("auth_mode_register")
                        ) {
                            Text("Create Account")
                        }
                    }

                    if (state.emailMode == EmailAuthMode.REGISTER) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_field")
                    )

                    BandPilotButton(
                        onClick = { onSubmitEmailAuth(fullName, email, password) },
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_submit_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = if (state.emailMode == EmailAuthMode.REGISTER) {
                                "Create Account & Verify Email"
                            } else {
                                "Sign In & Continue to MFA"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                AuthPrimaryTab.GOOGLE -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ieltsColors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Server-Mediated Google OAuth",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "All OAuth secrets stay safely on the BandPilot server. After Google confirmation, you'll verify your phone OTP to unlock your persistent Auth UID.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    BandPilotButton(
                        onClick = onLaunchGoogleOAuth,
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_google_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Continue with Google", style = MaterialTheme.typography.labelLarge)
                    }
                }

                AuthPrimaryTab.PHONE -> {
                    Text(
                        text = "Returning users who already linked a phone number can sign in with SMS OTP + Email verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number (E.164)") },
                        placeholder = { Text("e.g. +14155550199") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        leadingIcon = { Icon(Icons.Outlined.PhoneAndroid, contentDescription = null) },
                        shape = RoundedCornerShape(12.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_phone_field")
                    )

                    if (!state.phoneLoginChallengeSent) {
                        BandPilotButton(
                            onClick = { onStartPhoneLogin(phone) },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_send_otp_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Send SMS OTP", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        DevOtpPreviewBadge(code = state.activeChallenge?.devPreviewCode)
                        OutlinedTextField(
                            value = phoneOtp,
                            onValueChange = { phoneOtp = it.take(6) },
                            label = { Text("6-Digit SMS OTP Code") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_otp_field")
                        )
                        BandPilotButton(
                            onClick = { onVerifyPhoneLogin(phone, phoneOtp) },
                            enabled = !state.isLoading && phoneOtp.length == 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_verify_otp_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Verify SMS OTP", style = MaterialTheme.typography.labelLarge)
                        }
                        BandPilotTextButton(
                            onClick = { onStartPhoneLogin(phone) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Resend SMS Code")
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
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ieltsColors.borderSubtle),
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
                    tint = MaterialTheme.colorScheme.primary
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_verify_otp_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Verify Email Code", style = MaterialTheme.typography.labelLarge)
                }

                BandPilotOutlinedButton(
                    onClick = onResendEmailOtp,
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("auth_send_otp_btn"),
                        shape = RoundedCornerShape(12.dp)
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
                        shape = RoundedCornerShape(12.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_otp_field")
                    )
                    BandPilotButton(
                        onClick = { onVerifyPhoneMfaOtp(phoneInput, otpCode) },
                        enabled = !state.isLoading && otpCode.length == 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_verify_otp_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Verify & Unlock BandPilot", style = MaterialTheme.typography.labelLarge)
                    }
                    if (step == NextAuthStepDto.VERIFY_PHONE_OTP) {
                        BandPilotTextButton(
                            onClick = { onSendPhoneMfaOtp(null) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Resend SMS OTP")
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
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ieltsColors.aiGlow.copy(alpha = 0.45f)),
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
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.ieltsColors.borderSubtle,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
)
