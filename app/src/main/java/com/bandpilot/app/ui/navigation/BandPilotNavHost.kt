package com.bandpilot.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.di.AppContainer
import com.bandpilot.app.ui.auth.AuthRoute
import com.bandpilot.app.ui.components.FitnessDockTab
import com.bandpilot.app.ui.components.FitnessFloatingBottomDock
import com.bandpilot.app.ui.components.RecoveryEnrichmentModalBottomSheet
import com.bandpilot.app.ui.home.HomeRoute
import com.bandpilot.app.ui.paywall.PaywallModalBottomSheet
import com.bandpilot.app.ui.profile.ProfileRoute
import com.bandpilot.app.ui.report.ReportRoute
import com.bandpilot.app.ui.rewards.RewardsRoute
import com.bandpilot.app.ui.speaking.SpeakingRoute
import com.bandpilot.app.ui.theme.ieltsColors
import com.bandpilot.app.ui.writing.WritingRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BandPilotNavHost(
    appContainer: AppContainer
) {
    val entitlement by appContainer.userPreferencesRepository.entitlementState
        .collectAsStateWithLifecycle(initialValue = UserEntitlementState())
    val backStack = rememberNavBackStack(if (entitlement.isFullyVerified) HomeRoute else AuthRoute)
    var showPaywallSheet by rememberSaveable { mutableStateOf(false) }
    var showRecoverySheet by rememberSaveable { mutableStateOf(false) }
    var offeredRecoveryForUid by rememberSaveable { mutableStateOf<String?>(null) }
    var homeScrollToTopSignal by remember { mutableIntStateOf(0) }
    var rewardsScrollToTopSignal by remember { mutableIntStateOf(0) }
    var profileScrollToTopSignal by remember { mutableIntStateOf(0) }
    val navBackdropLayer = rememberGraphicsLayer()
    val navBackdropOriginHolder = remember { object { var value = Offset.Zero } }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val showPopupMessage: (String) -> Unit = { message ->
        snackbarScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(entitlement.isFullyVerified) {
        if (!entitlement.isFullyVerified) {
            showPaywallSheet = false
            showRecoverySheet = false
            offeredRecoveryForUid = null
            if (backStack.lastOrNull() != AuthRoute) {
                backStack.add(AuthRoute)
                while (backStack.size > 1) {
                    backStack.removeAt(0)
                }
            }
        } else if (backStack.lastOrNull() == AuthRoute) {
            backStack.add(HomeRoute)
            while (backStack.size > 1) {
                backStack.removeAt(0)
            }
            val uid = entitlement.authUid
            if (entitlement.needsRecoveryEnrichment &&
                !entitlement.recoveryPromptDismissed &&
                uid != null &&
                offeredRecoveryForUid != uid
            ) {
                offeredRecoveryForUid = uid
                delay(420L)
                showRecoverySheet = true
            }
        }
    }

    val currentKey = backStack.lastOrNull()
    val isHomeNow = entitlement.isFullyVerified && currentKey is HomeRoute
    val summaryVisitTracker = remember { object { var count = 1; var wasHome = isHomeNow } }
    if (isHomeNow && !summaryVisitTracker.wasHome) {
        summaryVisitTracker.count++
    }
    summaryVisitTracker.wasHome = isHomeNow
    val summaryVisitSignal = summaryVisitTracker.count

    var isDockCompact by remember { mutableStateOf(false) }
    val dockScrollTracker = remember { object { var accumulatedY = 0f } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val compactThresholdPx = remember(density) { with(density) { 18.dp.toPx() } }
    val expandThresholdPx = remember(density) { with(density) { 10.dp.toPx() } }
    val overPullExpandPx = remember(density) { with(density) { 18.dp.toPx() } }

    LaunchedEffect(currentKey) {
        isDockCompact = false
        dockScrollTracker.accumulatedY = 0f
    }
    val showBottomDock = entitlement.isFullyVerified &&
        (currentKey is HomeRoute || currentKey is RewardsRoute || currentKey is ProfileRoute)
    val currentShowBottomDock by androidx.compose.runtime.rememberUpdatedState(showBottomDock)
    val activeDockTab = when (currentKey) {
        is RewardsRoute -> FitnessDockTab.AWARDS
        is ProfileRoute -> FitnessDockTab.PROFILE
        else -> FitnessDockTab.SUMMARY
    }

    val dockNestedScrollConnection = remember(compactThresholdPx, expandThresholdPx, overPullExpandPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!currentShowBottomDock) return Offset.Zero
                val absY = kotlin.math.abs(consumed.y)
                val absX = kotlin.math.abs(consumed.x)
                if (absY > absX) {
                    if (consumed.y < -0.5f) {
                        if (!isDockCompact) {
                            dockScrollTracker.accumulatedY =
                                (dockScrollTracker.accumulatedY + consumed.y).coerceAtMost(0f)
                            if (dockScrollTracker.accumulatedY <= -compactThresholdPx) {
                                isDockCompact = true
                                dockScrollTracker.accumulatedY = 0f
                            }
                        } else {
                            dockScrollTracker.accumulatedY = 0f
                        }
                    } else if (consumed.y > 0.5f) {
                        if (isDockCompact) {
                            dockScrollTracker.accumulatedY =
                                (dockScrollTracker.accumulatedY + consumed.y).coerceAtLeast(0f)
                            if (dockScrollTracker.accumulatedY >= expandThresholdPx) {
                                isDockCompact = false
                                dockScrollTracker.accumulatedY = 0f
                            }
                        } else {
                            dockScrollTracker.accumulatedY = 0f
                        }
                    }
                } else if (
                    isDockCompact &&
                    source == NestedScrollSource.UserInput &&
                    consumed.y == 0f &&
                    available.y > overPullExpandPx
                ) {
                    isDockCompact = false
                    dockScrollTracker.accumulatedY = 0f
                }
                return Offset.Zero
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .nestedScroll(dockNestedScrollConnection)
                .onGloballyPositioned { coords ->
                    navBackdropOriginHolder.value = coords.positionInRoot()
                }
                .drawWithContent {
                    navBackdropLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(navBackdropLayer)
                }
        ) {
            NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
            },
            transitionSpec = {
                (slideInHorizontally(
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> fullWidth }
                ) + fadeIn(tween(durationMillis = 260))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> -fullWidth / 3 }
                    ) + fadeOut(tween(durationMillis = 220)))
            },
            popTransitionSpec = {
                (slideInHorizontally(
                    animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> -fullWidth / 3 }
                ) + fadeIn(tween(durationMillis = 240))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> fullWidth }
                    ) + fadeOut(tween(durationMillis = 220)))
            },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator()
            ),
            entryProvider = entryProvider {
                entry<AuthRoute> {
                    AuthRoute(appContainer = appContainer)
                }

                entry<HomeRoute> {
                    if (!entitlement.isFullyVerified) {
                        AuthRoute(appContainer = appContainer)
                    } else {
                        HomeRoute(
                            appContainer = appContainer,
                            suppressAutoRewardDialog = showPaywallSheet || showRecoverySheet,
                            scrollToTopSignal = homeScrollToTopSignal,
                            criteriaEntranceSignal = summaryVisitSignal,
                            onNavigateToWriting = { backStack.add(WritingRoute()) },
                            onNavigateToSpeaking = { backStack.add(SpeakingRoute()) },
                            onNavigateToReport = { attemptId ->
                                backStack.add(ReportRoute(attemptId = attemptId, showPostFreeMockPaywall = false))
                            },
                            onOpenRewards = {
                                if (backStack.lastOrNull() != RewardsRoute) {
                                    while (backStack.size > 1) {
                                        backStack.removeLastOrNull()
                                    }
                                    backStack.add(RewardsRoute)
                                }
                            },
                            onOpenRecoverySheet = { showRecoverySheet = true },
                            onOpenPaywall = { showPaywallSheet = true }
                        )
                    }
                }

                entry<ProfileRoute> {
                    if (!entitlement.isFullyVerified) {
                        AuthRoute(appContainer = appContainer)
                    } else {
                        ProfileRoute(
                            appContainer = appContainer,
                            scrollToTopSignal = profileScrollToTopSignal,
                            onBackToHome = {
                                while (backStack.size > 1 && backStack.lastOrNull() == ProfileRoute) {
                                    backStack.removeLastOrNull()
                                }
                            },
                            onOpenPaywall = { showPaywallSheet = true },
                            onOpenRecoverySheet = { showRecoverySheet = true },
                            onShowPopupMessage = showPopupMessage
                        )
                    }
                }

                entry<RewardsRoute> {
                    if (!entitlement.isFullyVerified) {
                        AuthRoute(appContainer = appContainer)
                    } else {
                        RewardsRoute(
                            appContainer = appContainer,
                            scrollToTopSignal = rewardsScrollToTopSignal,
                            onBackToSummary = {
                                while (backStack.size > 1 && backStack.lastOrNull() == RewardsRoute) {
                                    backStack.removeLastOrNull()
                                }
                            }
                        )
                    }
                }

                entry<WritingRoute> { key ->
                    if (!entitlement.isFullyVerified) {
                        AuthRoute(appContainer = appContainer)
                    } else {
                        WritingRoute(
                            promptId = key.promptId,
                            appContainer = appContainer,
                            onBackToHome = {
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                            },
                            onNavigateToReport = { attemptId, showPostFreeMockPaywall ->
                                backStack.removeLastOrNull()
                                backStack.add(
                                    ReportRoute(
                                        attemptId = attemptId,
                                        showPostFreeMockPaywall = showPostFreeMockPaywall
                                    )
                                )
                            }
                        )
                    }
                }

                entry<SpeakingRoute> { key ->
                    if (!entitlement.isFullyVerified) {
                        AuthRoute(appContainer = appContainer)
                    } else {
                        SpeakingRoute(
                            promptId = key.promptId,
                            appContainer = appContainer,
                            onBackToHome = {
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                            },
                            onNavigateToReport = { attemptId, showPostFreeMockPaywall ->
                                backStack.removeLastOrNull()
                                backStack.add(
                                    ReportRoute(
                                        attemptId = attemptId,
                                        showPostFreeMockPaywall = showPostFreeMockPaywall
                                    )
                                )
                            }
                        )
                    }
                }

                entry<ReportRoute> { key ->
                    if (!entitlement.isFullyVerified) {
                        AuthRoute(appContainer = appContainer)
                    } else {
                        ReportRoute(
                            attemptId = key.attemptId,
                            showPostFreeMockPaywall = key.showPostFreeMockPaywall,
                            appContainer = appContainer,
                            onDone = { shouldTriggerPaywall ->
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                                if (UserEntitlementState.MODULE_PAYWALL_ENABLED && shouldTriggerPaywall) {
                                    showPaywallSheet = true
                                }
                            }
                        )
                    }
                }
            }
        )
        }

        AnimatedVisibility(
            visible = showBottomDock,
            enter = slideInVertically(tween(240)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FitnessFloatingBottomDock(
                selectedTab = activeDockTab,
                isCompact = isDockCompact,
                profileInitial = if (entitlement.isSignedIn) entitlement.profileInitial else null,
                profilePhotoPath = if (entitlement.isSignedIn) entitlement.profilePhotoPath else null,
                backdropLayer = navBackdropLayer,
                backdropOriginProvider = { navBackdropOriginHolder.value },
                onSelect = { dockTab ->
                    isDockCompact = false
                    dockScrollTracker.accumulatedY = 0f
                    when (dockTab) {
                        FitnessDockTab.SUMMARY -> {
                            if (backStack.lastOrNull() == HomeRoute) {
                                homeScrollToTopSignal++
                            } else {
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                            }
                        }
                        FitnessDockTab.WRITING -> {
                            while (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                            if (entitlement.canStartWriting()) {
                                backStack.add(WritingRoute())
                            } else {
                                showPaywallSheet = true
                            }
                        }
                        FitnessDockTab.SPEAKING -> {
                            while (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                            if (entitlement.canStartSpeaking()) {
                                backStack.add(SpeakingRoute())
                            } else {
                                showPaywallSheet = true
                            }
                        }
                        FitnessDockTab.AWARDS -> {
                            if (backStack.lastOrNull() != RewardsRoute) {
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                                backStack.add(RewardsRoute)
                            } else {
                                rewardsScrollToTopSignal++
                            }
                        }
                        FitnessDockTab.PROFILE -> {
                            if (backStack.lastOrNull() != ProfileRoute) {
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                                backStack.add(ProfileRoute)
                            } else {
                                profileScrollToTopSignal++
                            }
                        }
                    }
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(100f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) { data ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background,
                    shadowElevation = 14.dp,
                    onClick = { data.dismiss() },
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .testTag("app_popup_snackbar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.background,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.background
                        )
                    }
                }
            }
        }
    }

    if (showRecoverySheet) {
        RecoveryEnrichmentModalBottomSheet(
            appContainer = appContainer,
            onShowMessage = showPopupMessage,
            onDismiss = { showRecoverySheet = false }
        )
    }

    if (showPaywallSheet) {
        PaywallModalBottomSheet(
            appContainer = appContainer,
            onDismiss = { showPaywallSheet = false }
        )
    }
}
