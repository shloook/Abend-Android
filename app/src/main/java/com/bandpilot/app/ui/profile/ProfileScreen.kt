package com.bandpilot.app.ui.profile

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.speech.SpeechRecognizer
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandpilot.app.BuildConfig
import com.bandpilot.app.audio.LocalSoundFeedback
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.remote.BandScoreMath
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.components.BandPilotButton
import com.bandpilot.app.ui.components.BandPilotOutlinedButton
import com.bandpilot.app.ui.components.BandPilotSegmentedTabs
import com.bandpilot.app.ui.components.BandPilotTextButton
import com.bandpilot.app.ui.components.LiquidGlassCard
import com.bandpilot.app.ui.components.ProfileRecoveryHealthCard
import com.bandpilot.app.ui.components.ProfileSilhouetteIcon
import com.bandpilot.app.ui.components.pressableScale
import com.bandpilot.app.ui.components.rememberProfileAvatarBitmap
import com.bandpilot.app.ui.theme.BandPilotWidthTier
import com.bandpilot.app.ui.theme.adaptiveWidth
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.theme.windowSpec
import com.bandpilot.app.ui.theme.withTabularNums
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private enum class AuthDialogMode {
    SIGN_IN,
    SIGN_UP
}

private enum class SupportSheetKind {
    HELP,
    SUPPORT,
    PRIVACY,
    CLEAR_DATA
}

private const val SUPPORT_EMAIL = "support@bandpilot.app"
private val TARGET_BAND_OPTIONS = listOf(6.5, 7.0, 7.5, 8.0, 8.5)

@Composable
fun ProfileRoute(
    appContainer: AppContainer,
    scrollToTopSignal: Int = 0,
    onBackToHome: () -> Unit = {},
    onOpenPaywall: () -> Unit,
    onOpenRecoverySheet: () -> Unit = {},
    onShowPopupMessage: ((String) -> Unit)? = null
) {
    val viewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.Factory(
            attemptRepository = appContainer.attemptRepository,
            preferencesRepository = appContainer.userPreferencesRepository,
            billingGateway = appContainer.billingGateway,
            sessionCoordinator = appContainer.sessionCoordinator
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ProfileScreen(
        state = state,
        scrollToTopSignal = scrollToTopSignal,
        onBackToHome = onBackToHome,
        onOpenPaywall = onOpenPaywall,
        onOpenRecoverySheet = onOpenRecoverySheet,
        onShowPopupMessage = onShowPopupMessage,
        onSignIn = viewModel::signIn,
        onSignUp = viewModel::signUp,
        onSignOut = viewModel::signOut,
        onUpdateProfilePhoto = viewModel::updateProfilePhoto,
        onRemoveProfilePhoto = viewModel::removeProfilePhoto,
        onToggleTheme = { viewModel.setDarkTheme(!state.entitlement.isDarkTheme) },
        onSetSoundEnabled = viewModel::setSoundEffectsEnabled,
        onSetTargetBand = viewModel::setTargetBand,
        onRestorePurchases = viewModel::restorePurchases,
        onClearStudyData = viewModel::clearStudyData,
        onShowMessage = viewModel::showInfoMessage,
        onDismissMessage = viewModel::dismissStatusMessage
    )
}

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    scrollToTopSignal: Int = 0,
    onBackToHome: () -> Unit = {},
    onOpenPaywall: () -> Unit,
    onOpenRecoverySheet: () -> Unit = {},
    onShowPopupMessage: ((String) -> Unit)? = null,
    onSignIn: (String, String) -> String?,
    onSignUp: (String, String, String) -> String?,
    onSignOut: () -> Unit,
    onUpdateProfilePhoto: (String) -> Unit = {},
    onRemoveProfilePhoto: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetTargetBand: (Double) -> Unit,
    onRestorePurchases: () -> Unit,
    onClearStudyData: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismissMessage: () -> Unit
) {
    val context = LocalContext.current
    val sound = LocalSoundFeedback.current
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var activeAuthMode by rememberSaveable { mutableStateOf<AuthDialogMode?>(null) }
    var activeSupportSheet by rememberSaveable { mutableStateOf<SupportSheetKind?>(null) }
    var showPhotoOptionsDialog by rememberSaveable { mutableStateOf(false) }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    saveProfileAvatarToInternalStorage(context, uri)
                }
                if (savedPath != null) {
                    sound.playSuccess()
                    onUpdateProfilePhoto(savedPath)
                } else {
                    onShowMessage("Could not load selected image.")
                }
            }
        }
    }

    val pickVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedUri
    )
    val legacyGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = handlePickedUri
    )

    val launchGalleryPicker: () -> Unit = {
        try {
            pickVisualMediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
            try {
                legacyGetContentLauncher.launch("image/*")
            } catch (_: ActivityNotFoundException) {
                onShowMessage("No photo picker available on this device.")
            }
        }
    }

    val speechAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        if (onShowPopupMessage != null) {
            onShowPopupMessage(message)
            onDismissMessage()
        } else {
            snackbarHostState.showSnackbar(message)
            onDismissMessage()
        }
    }

    val openAccountEditPhoto: () -> Unit = {
        if (state.entitlement.profilePhotoPath.isNullOrBlank()) {
            sound.playPopupOpen()
            launchGalleryPicker()
        } else {
            sound.playPopupOpen()
            showPhotoOptionsDialog = true
        }
    }
    val performLogOut: () -> Unit = {
        sound.playPopupDismiss()
        coroutineScope.launch(Dispatchers.IO) {
            clearStoredProfileAvatars(context)
        }
        onSignOut()
    }
    val profileMaxWidth = when (windowSpec.tier) {
        BandPilotWidthTier.MEDIUM -> 680.dp
        else -> windowSpec.maxContentWidth
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
            if (onShowPopupMessage == null) {
                SnackbarHost(hostState = snackbarHostState)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .adaptiveWidth(profileMaxWidth)
            ) {
                ProfileHeaderBlock(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = windowSpec.horizontalPadding,
                            end = windowSpec.horizontalPadding,
                            top = innerPadding.calculateTopPadding() + 14.dp,
                            bottom = if (windowSpec.isCompact) 10.dp else windowSpec.sectionSpacing
                        )
                )

                if (windowSpec.useTwoPaneProfile) {
                    val leftWeight = if (windowSpec.tier == BandPilotWidthTier.MEDIUM) 0.86f else 0.72f
                    val rightWeight = if (windowSpec.tier == BandPilotWidthTier.MEDIUM) 1.14f else 1.28f
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = windowSpec.horizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(windowSpec.gridGap),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(leftWeight)
                                .fillMaxHeight()
                                .padding(
                                    bottom = innerPadding.calculateBottomPadding() + windowSpec.bottomDockClearance
                                ),
                            verticalArrangement = Arrangement.Top
                        ) {
                            ProfileAccountCard(
                                state = state,
                                onSignInClick = {
                                    sound.playPopupOpen()
                                    activeAuthMode = AuthDialogMode.SIGN_IN
                                },
                                onSignUpClick = {
                                    sound.playPopupOpen()
                                    activeAuthMode = AuthDialogMode.SIGN_UP
                                },
                                onEditPhotoClick = openAccountEditPhoto,
                                onLogOutClick = performLogOut
                            )
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(rightWeight)
                                .fillMaxHeight()
                                .clipToBounds(),
                            contentPadding = PaddingValues(
                                top = 2.dp,
                                bottom = innerPadding.calculateBottomPadding() + windowSpec.bottomDockClearance
                            ),
                            verticalArrangement = Arrangement.spacedBy(windowSpec.sectionSpacing)
                        ) {
                            profilePreferenceCards(
                                state = state,
                                speechAvailable = speechAvailable,
                                context = context,
                                onOpenRecoverySheet = onOpenRecoverySheet,
                                onOpenPaywall = onOpenPaywall,
                                onRestorePurchases = onRestorePurchases,
                                onToggleTheme = onToggleTheme,
                                onSetSoundEnabled = onSetSoundEnabled,
                                onSetTargetBand = onSetTargetBand,
                                onShowMessage = onShowMessage,
                                onOpenSupportSheet = { activeSupportSheet = it }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds(),
                        contentPadding = PaddingValues(
                            start = windowSpec.horizontalPadding,
                            end = windowSpec.horizontalPadding,
                            top = 4.dp,
                            bottom = innerPadding.calculateBottomPadding() + windowSpec.bottomDockClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(windowSpec.sectionSpacing)
                    ) {
                        item(key = "account_card", contentType = "account_card") {
                            ProfileAccountCard(
                                state = state,
                                onSignInClick = {
                                    sound.playPopupOpen()
                                    activeAuthMode = AuthDialogMode.SIGN_IN
                                },
                                onSignUpClick = {
                                    sound.playPopupOpen()
                                    activeAuthMode = AuthDialogMode.SIGN_UP
                                },
                                onEditPhotoClick = openAccountEditPhoto,
                                onLogOutClick = performLogOut
                            )
                        }

                        profilePreferenceCards(
                            state = state,
                            speechAvailable = speechAvailable,
                            context = context,
                            onOpenRecoverySheet = onOpenRecoverySheet,
                            onOpenPaywall = onOpenPaywall,
                            onRestorePurchases = onRestorePurchases,
                            onToggleTheme = onToggleTheme,
                            onSetSoundEnabled = onSetSoundEnabled,
                            onSetTargetBand = onSetTargetBand,
                            onShowMessage = onShowMessage,
                            onOpenSupportSheet = { activeSupportSheet = it }
                        )
                    }
                }
            }
        }
    }

    val authMode = activeAuthMode
    if (authMode != null) {
        AuthModalDialog(
            initialMode = authMode,
            onDismiss = {
                sound.playPopupDismiss()
                activeAuthMode = null
            },
            onSubmitSignIn = { email, password ->
                val error = onSignIn(email, password)
                if (error == null) {
                    sound.playSuccess()
                    activeAuthMode = null
                }
                error
            },
            onSubmitSignUp = { name, email, password ->
                val error = onSignUp(name, email, password)
                if (error == null) {
                    sound.playSuccess()
                    activeAuthMode = null
                }
                error
            }
        )
    }

    when (activeSupportSheet) {
        SupportSheetKind.HELP -> {
            ProfileInfoModalDialog(
                title = "Help & IELTS Band Guide",
                sections = listOf(
                    "Writing Mock Format" to "Task 1 targets at least 150 words in 20 minutes; Task 2 targets at least 250 words in 40 minutes.",
                    "Speaking Mock Format" to "Progress smoothly through Part 1 (Interview), Part 2 (1-min prep + 2-min Cue Card talk), and Part 3 (Discussion). Keyboard input works anytime if microphone speech isn't available.",
                    "Scoring Criteria (0.0–9.0)" to "Every graded attempt scores Task Response / Achievement / Fluency, Coherence & Cohesion, Lexical Resource, and Grammar in 0.5 band increments."
                ),
                onDismiss = {
                    sound.playPopupDismiss()
                    activeSupportSheet = null
                }
            )
        }
        SupportSheetKind.SUPPORT -> {
            CustomerSupportDialog(
                onSendEmail = {
                    val launched = launchSupportEmailIntent(context)
                    if (!launched) {
                        copyTextToClipboard(context, "Abend Support", SUPPORT_EMAIL)
                        onShowMessage("No email app found — copied $SUPPORT_EMAIL")
                    }
                    activeSupportSheet = null
                },
                onCopyEmail = {
                    copyTextToClipboard(context, "Abend Support", SUPPORT_EMAIL)
                    onShowMessage("Copied $SUPPORT_EMAIL to clipboard")
                    activeSupportSheet = null
                },
                onDismiss = {
                    sound.playPopupDismiss()
                    activeSupportSheet = null
                }
            )
        }
        SupportSheetKind.PRIVACY -> {
            ProfileInfoModalDialog(
                title = "Privacy & On-Device Data",
                sections = listOf(
                    "Local-First Storage" to "All graded mocks, saved Band 8+ rewrites, digital awards, streaks, and local account profile details stay privately on your device.",
                    "No Embedded Secrets" to "Grading requests are routed securely without bundling API keys inside the application APK.",
                    "You Control Your Data" to "You can clear your saved mock history and mistake log anytime from Profile > Settings."
                ),
                onDismiss = {
                    sound.playPopupDismiss()
                    activeSupportSheet = null
                }
            )
        }
        SupportSheetKind.CLEAR_DATA -> {
            ConfirmClearDataDialog(
                onConfirm = {
                    sound.playPopupDismiss()
                    onClearStudyData()
                    activeSupportSheet = null
                },
                onDismiss = {
                    sound.playPopupDismiss()
                    activeSupportSheet = null
                }
            )
        }
        null -> Unit
    }

    if (showPhotoOptionsDialog && state.entitlement.isSignedIn) {
        ProfilePhotoOptionsDialog(
            initialLetter = state.entitlement.profileInitial,
            onChoosePhoto = {
                showPhotoOptionsDialog = false
                launchGalleryPicker()
            },
            onRemovePhoto = {
                sound.playTabChange()
                showPhotoOptionsDialog = false
                coroutineScope.launch(Dispatchers.IO) {
                    clearStoredProfileAvatars(context)
                }
                onRemoveProfilePhoto()
            },
            onDismiss = {
                sound.playPopupDismiss()
                showPhotoOptionsDialog = false
            }
        )
    }
}

private fun LazyListScope.profilePreferenceCards(
    state: ProfileUiState,
    speechAvailable: Boolean,
    context: Context,
    onOpenRecoverySheet: () -> Unit,
    onOpenPaywall: () -> Unit,
    onRestorePurchases: () -> Unit,
    onToggleTheme: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetTargetBand: (Double) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenSupportSheet: (SupportSheetKind) -> Unit
) {
    if (state.entitlement.isSignedIn) {
        item(key = "recovery_health_card", contentType = "recovery_health") {
            ProfileRecoveryHealthCard(
                entitlement = state.entitlement,
                onOpenSheet = onOpenRecoverySheet
            )
        }
    }

    item(key = "membership_card", contentType = "membership") {
        val sound = LocalSoundFeedback.current
        ProfileMembershipCard(
            state = state,
            onUpgradeClick = {
                sound.playPopupOpen()
                onOpenPaywall()
            },
            onRestoreClick = {
                sound.playTabChange()
                onRestorePurchases()
            }
        )
    }

    item(key = "settings_section", contentType = "settings") {
        val sound = LocalSoundFeedback.current
        ProfileSettingsCard(
            state = state,
            speechAvailable = speechAvailable,
            onToggleTheme = {
                sound.playTabChange()
                onToggleTheme()
            },
            onSetSoundEnabled = onSetSoundEnabled,
            onSetTargetBand = { band ->
                sound.playTabChange()
                onSetTargetBand(band)
            },
            onClearDataClick = {
                sound.playPopupOpen()
                onOpenSupportSheet(SupportSheetKind.CLEAR_DATA)
            }
        )
    }

    item(key = "support_section", contentType = "support") {
        val sound = LocalSoundFeedback.current
        ProfileSupportCard(
            onRatePlayStoreClick = {
                sound.playTabChange()
                if (!openPlayStoreListing(context)) {
                    onShowMessage("Play Store app not installed on this device.")
                }
            },
            onSupportClick = {
                sound.playPopupOpen()
                onOpenSupportSheet(SupportSheetKind.SUPPORT)
            },
            onHelpClick = {
                sound.playPopupOpen()
                onOpenSupportSheet(SupportSheetKind.HELP)
            },
            onPrivacyClick = {
                sound.playPopupOpen()
                onOpenSupportSheet(SupportSheetKind.PRIVACY)
            }
        )
    }

    item(key = "about_section", contentType = "about") {
        val sound = LocalSoundFeedback.current
        ProfileAboutCard(
            onQaBillingClick = {
                sound.playPopupOpen()
                onOpenPaywall()
            }
        )
    }
}

@Composable
private fun ProfileHeaderBlock(modifier: Modifier = Modifier) {
    val windowSpec = MaterialTheme.windowSpec
    Column(modifier = modifier) {
        Text(
            text = "Profile",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = windowSpec.pageTitleFontSize,
                lineHeight = windowSpec.pageTitleLineHeight,
                letterSpacing = (-0.8).sp
            ),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("profile_title")
        )
        Text(
            text = "Account, Preferences & Support",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileAccountCard(
    state: ProfileUiState,
    onSignInClick: () -> Unit,
    onSignUpClick: () -> Unit,
    onEditPhotoClick: () -> Unit,
    onLogOutClick: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    val avatarSize = windowSpec.profileAvatarSize
    val signedIn = state.entitlement.isSignedIn
    val displayName = state.entitlement.signedInName ?: "Guest Learner"
    val initial = state.entitlement.profileInitial
    val avatarBitmap = rememberProfileAvatarBitmap(
        if (signedIn) state.entitlement.profilePhotoPath else null
    )

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_account_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (windowSpec.useTwoPaneProfile) 20.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (windowSpec.useTwoPaneProfile) 16.dp else 14.dp)
        ) {
            val renderAvatar: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .size(avatarSize + 4.dp)
                        .let { base ->
                            if (signedIn) {
                                base
                                    .clip(CircleShape)
                                    .clickable(onClick = onEditPhotoClick)
                                    .testTag("profile_avatar_badge")
                            } else {
                                base.testTag("profile_avatar_badge")
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(avatarSize)
                            .clip(CircleShape)
                            .then(
                                if (signedIn && avatarBitmap != null) {
                                    Modifier.border(
                                        BorderStroke(1.5.dp, ieltsColors.dockActiveLime),
                                        CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .background(
                                when {
                                    signedIn && avatarBitmap != null -> ieltsColors.authTrackSurface
                                    signedIn -> ieltsColors.accentWellSurface
                                    else -> ieltsColors.authTrackSurface
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            signedIn && avatarBitmap != null -> {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.High,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                            signedIn -> {
                                Text(
                                    text = initial,
                                    style = if (windowSpec.isCompact) {
                                        MaterialTheme.typography.headlineSmall
                                    } else {
                                        MaterialTheme.typography.headlineMedium
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ieltsColors.dockActiveLime
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = ProfileSilhouetteIcon,
                                    contentDescription = "Guest Learner",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(avatarSize * 0.52f)
                                )
                            }
                        }
                    }

                    if (signedIn) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(if (windowSpec.isCompact) 22.dp else 26.dp),
                            shape = CircleShape,
                            color = ieltsColors.tactileButtonSurface,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit profile picture",
                                    tint = ieltsColors.tactileButtonContent,
                                    modifier = Modifier.size(if (windowSpec.isCompact) 12.dp else 15.dp)
                                )
                            }
                        }
                    }
                }
            }

            val renderDetails: @Composable (Modifier, Boolean) -> Unit = { detailsModifier, centered ->
                val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
                val textAlign = if (centered) TextAlign.Center else TextAlign.Start
                Column(
                    modifier = detailsModifier,
                    horizontalAlignment = alignment,
                    verticalArrangement = Arrangement.spacedBy(if (centered) 5.dp else 3.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = textAlign,
                        maxLines = if (centered) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("profile_account_name")
                    )
                    Text(
                        text = state.entitlement.signedInEmail
                            ?: state.entitlement.phoneNumber
                            ?: "Verified Abend Account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = textAlign,
                        maxLines = if (centered) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (signedIn) {
                        val factors = buildList {
                            if (state.entitlement.emailVerified) add("Email Verified")
                            if (state.entitlement.phoneVerified) add("Phone MFA")
                            if (state.entitlement.googleLinked) add("Google")
                        }.joinToString(" · ")
                        val uidSuffix = state.entitlement.authUid?.take(14) ?: ""
                        Text(
                            text = if (factors.isNotEmpty()) "$factors ($uidSuffix…)" else "UID $uidSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = textAlign,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${state.totalMocksCompleted} Mocks · ${state.currentStreakDays}d Streak · Target ${
                            BandScoreMath.formatBand(state.entitlement.targetBand)
                        }",
                        style = MaterialTheme.typography.labelSmall.withTabularNums(),
                        color = ieltsColors.bandHigh,
                        textAlign = textAlign
                    )
                }
            }

            if (windowSpec.useTwoPaneProfile) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    renderAvatar()
                    renderDetails(Modifier.fillMaxWidth(), true)
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    renderAvatar()
                    renderDetails(Modifier.weight(1f), false)
                }
            }

            if (signedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BandPilotOutlinedButton(
                        onClick = onEditPhotoClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(windowSpec.actionButtonHeight)
                            .testTag("profile_edit_photo_btn"),
                        shape = RoundedCornerShape(999.dp),
                        border = null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ieltsColors.secondaryButtonSurface,
                            contentColor = ieltsColors.secondaryButtonContent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(if (windowSpec.isCompact) 17.dp else 20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Edit Photo",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                    BandPilotOutlinedButton(
                        onClick = onLogOutClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(windowSpec.actionButtonHeight)
                            .testTag("profile_logout_btn"),
                        shape = RoundedCornerShape(999.dp),
                        border = null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ieltsColors.highlightGrammarBg,
                            contentColor = ieltsColors.bandLow
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(if (windowSpec.isCompact) 17.dp else 20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Log Out",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BandPilotButton(
                        onClick = onSignInClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(windowSpec.actionButtonHeight)
                            .testTag("profile_signin_btn"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ieltsColors.tactileButtonSurface,
                            contentColor = ieltsColors.tactileButtonContent
                        )
                    ) {
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                    BandPilotOutlinedButton(
                        onClick = onSignUpClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(windowSpec.actionButtonHeight)
                            .testTag("profile_signup_btn"),
                        shape = RoundedCornerShape(999.dp),
                        border = null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ieltsColors.secondaryButtonSurface,
                            contentColor = ieltsColors.secondaryButtonContent
                        )
                    ) {
                        Text(
                            text = "Sign Up",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMembershipCard(
    state: ProfileUiState,
    onUpgradeClick: () -> Unit,
    onRestoreClick: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    val windowSpec = MaterialTheme.windowSpec
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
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
                    Box(
                        modifier = Modifier
                            .size(if (windowSpec.isCompact) 36.dp else 44.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.entitlement.hasExamPass || !UserEntitlementState.MODULE_PAYWALL_ENABLED) {
                                    ieltsColors.highlightVocabBg
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.entitlement.hasExamPass || !UserEntitlementState.MODULE_PAYWALL_ENABLED) {
                                Icons.Outlined.Verified
                            } else {
                                Icons.Outlined.Lock
                            },
                            contentDescription = null,
                            tint = if (state.entitlement.hasExamPass || !UserEntitlementState.MODULE_PAYWALL_ENABLED) {
                                ieltsColors.bandHigh
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(if (windowSpec.isCompact) 18.dp else 22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = when {
                                state.entitlement.hasExamPass -> "Exam Pass Active"
                                !UserEntitlementState.MODULE_PAYWALL_ENABLED -> "Open Testing Access"
                                else -> "Free Trial Plan"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                state.entitlement.hasExamPass -> "Unlimited Writing & Speaking mocks unlocked"
                                !UserEntitlementState.MODULE_PAYWALL_ENABLED -> "All Writing & Speaking sessions active"
                                else -> "${state.entitlement.totalRemainingFreeMocks} free mock test(s) left"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (UserEntitlementState.MODULE_PAYWALL_ENABLED && !state.entitlement.hasExamPass) {
                    BandPilotButton(
                        onClick = onUpgradeClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(windowSpec.actionButtonHeight)
                            .testTag("profile_upgrade_btn"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ieltsColors.tactileButtonSurface,
                            contentColor = ieltsColors.tactileButtonContent
                        )
                    ) {
                        Text(
                            text = "Upgrade Pass",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                BandPilotOutlinedButton(
                    onClick = onRestoreClick,
                    enabled = !state.isRestoring,
                    modifier = Modifier
                        .weight(1f)
                        .height(windowSpec.actionButtonHeight)
                        .testTag("profile_restore_btn"),
                    shape = RoundedCornerShape(999.dp),
                    border = null,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ieltsColors.secondaryButtonSurface,
                        contentColor = ieltsColors.secondaryButtonContent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(if (windowSpec.isCompact) 16.dp else 20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isRestoring) "Checking..." else "Restore",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileSettingsCard(
    state: ProfileUiState,
    speechAvailable: Boolean,
    onToggleTheme: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetTargetBand: (Double) -> Unit,
    onClearDataClick: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("SETTINGS & PREFERENCES")
        Spacer(modifier = Modifier.height(8.dp))
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileToggleRow(
                    icon = if (state.entitlement.isDarkTheme) {
                        Icons.Outlined.DarkMode
                    } else {
                        Icons.Outlined.LightMode
                    },
                    iconTint = ieltsColors.bandHigh,
                    title = "Appearance Theme",
                    subtitle = if (state.entitlement.isDarkTheme) {
                        "Midnight Academic (Dark)"
                    } else {
                        "Oxford Paper (Light)"
                    },
                    checked = state.entitlement.isDarkTheme,
                    onCheckedChange = { onToggleTheme() },
                    testTag = "profile_theme_switch"
                )
                SettingsDivider()
                ProfileToggleRow(
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    iconTint = ieltsColors.aiGlow,
                    title = "Sound Effects",
                    subtitle = "Tab switch, popup & reward chimes",
                    checked = state.entitlement.soundEffectsEnabled,
                    onCheckedChange = onSetSoundEnabled,
                    testTag = "profile_sound_switch"
                )
                SettingsDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Target IELTS Band",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = BandScoreMath.formatBand(state.entitlement.targetBand),
                            style = MaterialTheme.typography.labelLarge.withTabularNums(),
                            fontWeight = FontWeight.Bold,
                            color = ieltsColors.bandHigh
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TARGET_BAND_OPTIONS.forEach { bandOption ->
                            val selected = state.entitlement.targetBand == bandOption
                            val chipInteraction = remember { MutableInteractionSource() }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(
                                        interactionSource = chipInteraction,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = { onSetTargetBand(bandOption) }
                                    )
                                    .testTag("target_band_${BandScoreMath.formatBand(bandOption)}"),
                                color = if (selected) {
                                    ieltsColors.tactileButtonSurface
                                } else {
                                    ieltsColors.authTrackSurface
                                },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = BandScoreMath.formatBand(bandOption),
                                        style = MaterialTheme.typography.labelMedium.withTabularNums(),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            ieltsColors.tactileButtonContent
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                SettingsDivider()
                ProfileInfoRow(
                    icon = Icons.Outlined.GraphicEq,
                    iconTint = if (speechAvailable) ieltsColors.bandHigh else ieltsColors.bandMid,
                    title = "Voice Recognition",
                    trailingText = if (speechAvailable) "Ready" else "Text fallback"
                )
                SettingsDivider()
                ProfileActionRow(
                    icon = Icons.Outlined.DeleteSweep,
                    iconTint = ieltsColors.bandLow,
                    title = "Clear Local Study Data",
                    subtitle = "${state.totalMocksCompleted} mocks · ${state.totalMistakesSaved} saved upgrades",
                    onClick = onClearDataClick,
                    testTag = "profile_clear_data_btn"
                )
            }
        }
    }
}

@Composable
private fun ProfileSupportCard(
    onRatePlayStoreClick: () -> Unit,
    onSupportClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPrivacyClick: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("HELP, STORE & SUPPORT")
        Spacer(modifier = Modifier.height(8.dp))
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileActionRow(
                    icon = Icons.Outlined.StarOutline,
                    iconTint = ieltsColors.bandMid,
                    iconContainerColor = ieltsColors.neutralIconBox,
                    title = "Rate on Google Play Store",
                    subtitle = "Leave a review for Abend",
                    onClick = onRatePlayStoreClick,
                    testTag = "profile_rate_btn"
                )
                SettingsDivider()
                ProfileActionRow(
                    icon = Icons.Outlined.SupportAgent,
                    iconTint = ieltsColors.aiGlow,
                    iconContainerColor = ieltsColors.neutralIconBox,
                    title = "Customer Support",
                    subtitle = SUPPORT_EMAIL,
                    onClick = onSupportClick,
                    testTag = "profile_support_btn"
                )
                SettingsDivider()
                ProfileActionRow(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    iconTint = ieltsColors.bandHigh,
                    iconContainerColor = ieltsColors.neutralIconBox,
                    title = "Help & IELTS Rubric Guide",
                    subtitle = "Scoring, timing & Speaking setup tips",
                    onClick = onHelpClick,
                    testTag = "profile_help_btn"
                )
                SettingsDivider()
                ProfileActionRow(
                    icon = Icons.Outlined.PrivacyTip,
                    iconTint = ieltsColors.bandHigh,
                    iconContainerColor = ieltsColors.neutralIconBox,
                    title = "Privacy & On-Device Data",
                    subtitle = "Local-first storage & grading security",
                    onClick = onPrivacyClick,
                    testTag = "profile_privacy_btn"
                )
            }
        }
    }
}

@Composable
private fun ProfileAboutCard(
    onQaBillingClick: () -> Unit
) {
    val ieltsColors = MaterialTheme.ieltsColors
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("APP INFO")
        Spacer(modifier = Modifier.height(8.dp))
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileInfoRow(
                    icon = Icons.Outlined.Info,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "App Version",
                    trailingText = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    testTag = "profile_version_row"
                )
                SettingsDivider()
                ProfileInfoRow(
                    icon = Icons.Outlined.Verified,
                    iconTint = ieltsColors.textMuted,
                    title = "Android Runtime",
                    trailingText = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
                )
                if (BuildConfig.DEBUG) {
                    SettingsDivider()
                    ProfileActionRow(
                        icon = Icons.Outlined.Tune,
                        iconTint = ieltsColors.bandHigh,
                        title = "QA Billing Controls",
                        subtitle = "Toggle mock Exam Pass or reset free trials",
                        onClick = onQaBillingClick,
                        testTag = "profile_qa_billing_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModalDialog(
    initialMode: AuthDialogMode,
    onDismiss: () -> Unit,
    onSubmitSignIn: (String, String) -> String?,
    onSubmitSignUp: (String, String, String) -> String?
) {
    val ieltsColors = MaterialTheme.ieltsColors
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            tintAlpha = 0.99f,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .adaptiveWidth(MaterialTheme.windowSpec.dialogMaxWidth)
                .testTag("auth_modal_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (mode == AuthDialogMode.SIGN_IN) "Welcome Back" else "Create Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                BandPilotSegmentedTabs(
                    labels = listOf("Sign In", "Sign Up"),
                    selectedIndex = if (mode == AuthDialogMode.SIGN_IN) 0 else 1,
                    onSelect = { index ->
                        mode = if (index == 0) AuthDialogMode.SIGN_IN else AuthDialogMode.SIGN_UP
                        errorMessage = null
                    }
                )

                if (mode == AuthDialogMode.SIGN_UP) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMessage = null
                        },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_name_field"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Email Address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Password (6+ chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(
                    text = "Saved locally on your device. No external password upload.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ieltsColors.textMuted
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ieltsColors.bandLow
                    )
                }

                BandPilotButton(
                    onClick = {
                        errorMessage = if (mode == AuthDialogMode.SIGN_IN) {
                            onSubmitSignIn(email, password)
                        } else {
                            onSubmitSignUp(name, email, password)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ieltsColors.tactileButtonSurface,
                        contentColor = ieltsColors.tactileButtonContent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_submit_btn"),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (mode == AuthDialogMode.SIGN_IN) "Sign In" else "Create Account",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                BandPilotTextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun ProfileInfoModalDialog(
    title: String,
    sections: List<Pair<String, String>>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            tintAlpha = 0.99f,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .adaptiveWidth(MaterialTheme.windowSpec.dialogMaxWidth)
                .testTag("profile_info_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                sections.forEach { (heading, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                BandPilotButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.ieltsColors.tactileButtonSurface,
                        contentColor = MaterialTheme.ieltsColors.tactileButtonContent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("profile_info_close_btn"),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun CustomerSupportDialog(
    onSendEmail: () -> Unit,
    onCopyEmail: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            tintAlpha = 0.99f,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .adaptiveWidth(MaterialTheme.windowSpec.dialogMaxWidth)
                .testTag("profile_support_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Customer Support",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Need help with billing restore, speech recognition, or IELTS grading feedback? Reach out with your device info pre-filled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            tint = MaterialTheme.ieltsColors.aiGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = SUPPORT_EMAIL,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BandPilotOutlinedButton(
                        onClick = onCopyEmail,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(999.dp),
                        border = null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.ieltsColors.secondaryButtonSurface,
                            contentColor = MaterialTheme.ieltsColors.secondaryButtonContent
                        )
                    ) {
                        Text("Copy Email")
                    }
                    BandPilotButton(
                        onClick = onSendEmail,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.ieltsColors.tactileButtonSurface,
                            contentColor = MaterialTheme.ieltsColors.tactileButtonContent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Email Us")
                    }
                }
                BandPilotTextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun ConfirmClearDataDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            tintAlpha = 0.99f,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .adaptiveWidth(MaterialTheme.windowSpec.dialogMaxWidth)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Clear Local Study Data?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "This removes all saved Writing & Speaking mock reports, band history, and saved Band 8+ Mistake Log upgrades from this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BandPilotOutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(999.dp),
                        border = null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.ieltsColors.secondaryButtonSurface,
                            contentColor = MaterialTheme.ieltsColors.secondaryButtonContent
                        )
                    ) {
                        Text("Keep Data")
                    }
                    BandPilotButton(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.ieltsColors.bandLow,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Clear All")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 1.sp,
        color = MaterialTheme.ieltsColors.textMuted,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun ProfileToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon = icon, tint = iconTint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.ieltsColors.switchCheckedThumb,
                checkedTrackColor = MaterialTheme.ieltsColors.switchCheckedTrack,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = MaterialTheme.ieltsColors.switchUncheckedThumb,
                uncheckedTrackColor = MaterialTheme.ieltsColors.switchUncheckedTrack,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    iconContainerColor: Color? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressableScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(
            icon = icon,
            tint = iconTint,
            containerColor = iconContainerColor
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.ieltsColors.textMuted,
            modifier = Modifier.size(MaterialTheme.windowSpec.chevronIconSize)
        )
    }
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    trailingText: String,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon = icon, tint = iconTint)
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelMedium.withTabularNums(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun IconBadge(
    icon: ImageVector,
    tint: Color,
    containerColor: Color? = null
) {
    val windowSpec = MaterialTheme.windowSpec
    val resolvedBg = containerColor?.takeOrElse { tint.copy(alpha = 0.14f) } ?: tint.copy(alpha = 0.14f)
    Box(
        modifier = Modifier
            .size(windowSpec.profileIconBadgeSize)
            .clip(RoundedCornerShape(10.dp))
            .background(resolvedBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(windowSpec.profileRowIconSize)
        )
    }
}

private fun openPlayStoreListing(context: Context): Boolean {
    val pkg = context.packageName
    val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(marketIntent)
        true
    } catch (_: ActivityNotFoundException) {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(webIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}

private fun launchSupportEmailIntent(context: Context): Boolean {
    val subject = Uri.encode("Abend Support · v${BuildConfig.VERSION_NAME}")
    val body = Uri.encode(
        "App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})\n\n" +
            "Describe your question:\n"
    )
    val intent = Intent(
        Intent.ACTION_SENDTO,
        Uri.parse("mailto:$SUPPORT_EMAIL?subject=$subject&body=$body")
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun ProfilePhotoOptionsDialog(
    initialLetter: String,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            tintAlpha = 0.99f,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .adaptiveWidth(MaterialTheme.windowSpec.dialogMaxWidth)
                .testTag("profile_photo_options_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Profile Picture",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                BandPilotButton(
                    onClick = onChoosePhoto,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.ieltsColors.tactileButtonSurface,
                        contentColor = MaterialTheme.ieltsColors.tactileButtonContent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Choose New Photo")
                }
                BandPilotOutlinedButton(
                    onClick = onRemovePhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(999.dp),
                    border = null,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.ieltsColors.secondaryButtonSurface,
                        contentColor = MaterialTheme.ieltsColors.secondaryButtonContent
                    )
                ) {
                    Text("Use First Letter ($initialLetter)")
                }
                BandPilotTextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

private fun saveProfileAvatarToInternalStorage(context: Context, sourceUri: Uri): String? {
    return runCatching {
        val bitmap: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxDim = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                if (maxDim > 768) {
                    val ratio = 768f / maxDim
                    decoder.setTargetSize(
                        (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                        (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / sampleSize > 768) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize.coerceAtLeast(1) }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null
        }

        val scaled = Bitmap.createScaledBitmap(bitmap, 256, (bitmap.height * (256f / bitmap.width.coerceAtLeast(1))).roundToInt().coerceAtLeast(1), true)
        val baos = java.io.ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
        val bytes = baos.toByteArray()
        clearStoredProfileAvatars(context)
        "data:image/jpeg;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
    }.getOrNull()
}

private fun clearStoredProfileAvatars(context: Context, keepFileName: String? = null) {
    runCatching {
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("profile_avatar_") &&
                file.name.endsWith(".jpg") &&
                file.name != keepFileName
            ) {
                file.delete()
            }
        }
    }
}
