package com.bandpilot.app

import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.billing.BillingGateway
import com.bandpilot.app.data.billing.BillingOutcome
import com.bandpilot.app.data.billing.BillingProductInfo
import com.bandpilot.app.data.local.AttemptRepository
import com.bandpilot.app.data.local.GradedAttempt
import com.bandpilot.app.data.local.MistakeLogEntity
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.prompts.BffPromptRepository
import com.bandpilot.app.data.prompts.CueCardPrompt
import com.bandpilot.app.data.prompts.PromptRepository
import com.bandpilot.app.data.prompts.SpeakingPromptSet
import com.bandpilot.app.data.prompts.WritingPrompt
import com.bandpilot.app.data.prompts.WritingTaskType
import com.bandpilot.app.data.remote.AttemptDto
import com.bandpilot.app.data.remote.AttemptResponseDto
import com.bandpilot.app.data.remote.AuthConfigDto
import com.bandpilot.app.data.remote.AuthPayloadDto
import com.bandpilot.app.data.remote.BffApiException
import com.bandpilot.app.data.remote.BffGateway
import com.bandpilot.app.data.remote.BffUserDto
import com.bandpilot.app.data.remote.BootstrapPayloadDto
import com.bandpilot.app.data.remote.BulkMistakeRequestDto
import com.bandpilot.app.data.remote.BulkMistakeResponseDto
import com.bandpilot.app.data.remote.CriteriaAverageDto
import com.bandpilot.app.data.remote.CriteriaBreakdownDto
import com.bandpilot.app.data.remote.CriterionScoreDto
import com.bandpilot.app.data.remote.DashboardSummaryDto
import com.bandpilot.app.data.remote.DigitalRewardDto
import com.bandpilot.app.data.remote.EntitlementDto
import com.bandpilot.app.data.remote.ExamModule
import com.bandpilot.app.data.remote.GoogleLinkStartResponseDto
import com.bandpilot.app.data.remote.GradeResponseDto
import com.bandpilot.app.data.remote.GradeSessionRequestDto
import com.bandpilot.app.data.remote.GradeSessionResponseDto
import com.bandpilot.app.data.remote.MistakeDto
import com.bandpilot.app.data.remote.NextAuthStepDto
import com.bandpilot.app.data.remote.OkBootstrapResponseDto
import com.bandpilot.app.data.remote.OtpChallengeDto
import com.bandpilot.app.data.remote.PhoneLoginStartResponseDto
import com.bandpilot.app.data.remote.PromptsPayloadDto
import com.bandpilot.app.data.remote.RewardDashboardDto
import com.bandpilot.app.data.remote.SaveMistakeRequestDto
import com.bandpilot.app.data.remote.SaveMistakeResponseDto
import com.bandpilot.app.data.remote.SentenceUpgradeDto
import com.bandpilot.app.data.remote.StreakSummaryDto
import com.bandpilot.app.data.remote.UpdateProfileRequestDto
import com.bandpilot.app.data.remote.UpdateSettingsRequestDto
import com.bandpilot.app.data.remote.UserSettingsDto
import com.bandpilot.app.speech.SpeechCaptureController
import com.bandpilot.app.speech.SpeechCaptureState
import com.bandpilot.app.ui.auth.AuthViewModel
import com.bandpilot.app.ui.auth.EmailAuthMode
import com.bandpilot.app.ui.components.RecoveryEnrichmentViewModel
import com.bandpilot.app.ui.home.HomeEvent
import com.bandpilot.app.ui.home.HomeViewModel
import com.bandpilot.app.ui.profile.ProfileViewModel
import com.bandpilot.app.ui.report.ReportViewModel
import com.bandpilot.app.ui.rewards.RewardsEvent
import com.bandpilot.app.ui.rewards.RewardsViewModel
import com.bandpilot.app.ui.speaking.SpeakingEvent
import com.bandpilot.app.ui.speaking.SpeakingStage
import com.bandpilot.app.ui.speaking.SpeakingViewModel
import com.bandpilot.app.ui.writing.WritingEvent
import com.bandpilot.app.ui.writing.WritingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelFlowsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun authMfaAndPersistentDataRestoration_restoresHistoryAwardsSettingsAcrossSignOut() = runTest {
        val prefs = FakePreferencesRepository()
        val attempts = FakeAttemptRepository()
        val bff = InMemoryBffGateway()
        val promptRepo = BffPromptRepository(bff)
        val coordinator = BffSessionCoordinator(
            bffGateway = bff,
            preferencesRepository = prefs,
            attemptRepository = attempts,
            promptRepository = promptRepo,
            tokenRef = AtomicReference(null)
        )
        val billing = FakeBillingGateway(prefs)

        val authVm = AuthViewModel(coordinator, prefs)
        val homeVm = HomeViewModel(attempts, prefs, billing, coordinator)
        val profileVm = ProfileViewModel(attempts, prefs, billing, coordinator)

        val collectAuth = launch { authVm.uiState.collect {} }
        val collectHome = launch { homeVm.uiState.collect {} }
        val collectProfile = launch { profileVm.uiState.collect {} }
        advanceUntilIdle()

        // Initially unauthenticated
        assertFalse(prefs.entitlementState.value.isFullyVerified)

        // Step 1: Register with email/password -> VERIFY_EMAIL
        authVm.selectEmailMode(EmailAuthMode.REGISTER)
        authVm.submitEmailAuth("Shlok", "shlok@bandpilot.app", "Secret123")
        advanceUntilIdle()
        assertFalse(authVm.uiState.value.entitlement.isFullyVerified)
        assertEquals(NextAuthStepDto.VERIFY_EMAIL, authVm.uiState.value.activeMfaStep)

        // Step 2: Verify email -> immediately unlocked (only 1 auth method needed)
        authVm.verifyEmailOtp(authVm.uiState.value.activeChallenge!!.devPreviewCode!!)
        advanceUntilIdle()

        assertTrue(prefs.entitlementState.value.isFullyVerified)
        assertEquals(33, prefs.entitlementState.value.recoveryHealthPercent)
        assertTrue(prefs.entitlementState.value.needsRecoveryEnrichment)
        val originalUid = prefs.entitlementState.value.authUid!!
        assertFalse(homeVm.uiState.value.criteriaSummary.hasEvaluatedData)
        assertNull(homeVm.uiState.value.criteriaSummary.taskResponse)
        assertNull(homeVm.uiState.value.estimatedBand)

        // Post-sign-in optional recovery enrichment links Phone OTP onto same Auth UID -> 67%
        val recoveryVm = RecoveryEnrichmentViewModel(coordinator, prefs)
        val collectRecovery = launch { recoveryVm.uiState.collect {} }
        recoveryVm.sendPhoneLinkOtp("+14155550199")
        advanceUntilIdle()
        recoveryVm.verifyPhoneLinkOtp("+14155550199", recoveryVm.uiState.value.phoneChallenge!!.devPreviewCode!!)
        advanceUntilIdle()
        assertEquals(67, prefs.entitlementState.value.recoveryHealthPercent)
        assertEquals(originalUid, prefs.entitlementState.value.authUid)

        // Dismissible recovery banner persistence check
        assertFalse(prefs.entitlementState.value.recoveryPromptDismissed)
        homeVm.onDismissRecoveryBanner()
        advanceUntilIdle()
        assertTrue(prefs.entitlementState.value.recoveryPromptDismissed)

        // Complete a writing mock -> updates Criteria Rings & Awards
        val writingVm = WritingViewModel(null, promptRepo, coordinator, prefs)
        advanceUntilIdle()
        writingVm.onResponseChanged(
            "Universities foster both critical inquiry and career readiness when curricula unite research methodology with applied training."
        )
        writingVm.submitForGrading()
        advanceUntilIdle()

        assertEquals(1, homeVm.uiState.value.totalMocksCompleted)
        assertTrue(homeVm.uiState.value.criteriaSummary.hasEvaluatedData)
        assertEquals(7.0, homeVm.uiState.value.criteriaSummary.taskResponse!!, 0.001)
        assertEquals(1, homeVm.uiState.value.rewardsState.unlockedCount)

        // Update Target Band & Profile Photo
        profileVm.setTargetBand(8.0)
        profileVm.updateProfilePhoto("data:image/jpeg;base64,TESTAVATAR")
        advanceUntilIdle()
        assertEquals(8.0, homeVm.uiState.value.entitlement.targetBand, 0.001)

        // Sign Out -> clears local DB + session + dashboard completely
        profileVm.signOut()
        advanceUntilIdle()
        assertFalse(prefs.entitlementState.value.isFullyVerified)
        assertEquals(0, homeVm.uiState.value.totalMocksCompleted)
        assertTrue(attempts.observeRecentAttempts().first().isEmpty())

        // Sign Back In with Email directly (no mandatory 2nd MFA wall) -> exact same Auth UID & restored progress!
        authVm.selectEmailMode(EmailAuthMode.SIGN_IN)
        authVm.submitEmailAuth("", "shlok@bandpilot.app", "Secret123")
        advanceUntilIdle()

        assertTrue(prefs.entitlementState.value.isFullyVerified)
        assertEquals(originalUid, prefs.entitlementState.value.authUid)
        assertEquals(1, homeVm.uiState.value.totalMocksCompleted)
        assertEquals(8.0, homeVm.uiState.value.entitlement.targetBand, 0.001)
        assertEquals("data:image/jpeg;base64,TESTAVATAR", homeVm.uiState.value.entitlement.profilePhotoPath)
        assertEquals(1, homeVm.uiState.value.rewardsState.unlockedCount)

        collectRecovery.cancel()
        collectAuth.cancel()
        collectHome.cancel()
        collectProfile.cancel()
    }

    @Test
    fun writingAndSpeakingFlows_keepModulesOpenAndUpdateDashboard() = runTest {
        val (coordinator, prefs, _, promptRepo, bff) = createAuthenticatedHarness()
        val speech = FakeSpeechController()

        val writingVm = WritingViewModel(null, promptRepo, coordinator, prefs)
        advanceUntilIdle()
        val writingEvents = mutableListOf<WritingEvent>()
        val wJob = launch { writingVm.events.collect { writingEvents.add(it) } }

        writingVm.onResponseChanged("Remote work reduces commuting time and raises flexibility for urban professionals across growing cities.")
        assertTrue(writingVm.uiState.value.isTimerRunning)
        writingVm.submitForGrading()
        advanceUntilIdle()

        val wNav = writingEvents.filterIsInstance<WritingEvent.NavigateToReport>().single()
        assertFalse(wNav.showPostFreeMockPaywall)
        assertTrue(prefs.entitlementState.value.canStartWriting())
        wJob.cancel()

        val speakingVm = SpeakingViewModel(null, promptRepo, coordinator, prefs, speech)
        advanceUntilIdle()
        val speakingEvents = mutableListOf<SpeakingEvent>()
        val sJob = launch { speakingVm.events.collect { speakingEvents.add(it) } }

        speakingVm.onActiveTranscriptEdited("I practise spoken fluency every morning before work.")
        speakingVm.advanceToPart2Prep()
        assertEquals(SpeakingStage.PART_2_PREP, speakingVm.uiState.value.stage)
        speakingVm.startPart2Talk()
        assertEquals(SpeakingStage.PART_2_TALK, speakingVm.uiState.value.stage)
        speakingVm.advanceToPart3()
        speakingVm.onActiveTranscriptEdited("Consistent deliberate practice builds lasting articulation.")
        speakingVm.submitForGrading()
        advanceUntilIdle()

        val sNav = speakingEvents.filterIsInstance<SpeakingEvent.NavigateToReport>().single()
        assertFalse(sNav.showPostFreeMockPaywall)
        assertTrue(prefs.entitlementState.value.canStartSpeaking())
        assertEquals(2, bff.gradedCount)
        sJob.cancel()
    }

    @Test
    fun writingErrorRecovery_preservesDraftResumesTimerAndRetriesServerCleanly() = runTest {
        val (coordinator, prefs, _, promptRepo, bff) = createAuthenticatedHarness()
        bff.failNextGradeWith = BffApiException.RateLimited("Server rate limit reached")

        val vm = WritingViewModel(null, promptRepo, coordinator, prefs)
        advanceUntilIdle()

        val events = mutableListOf<WritingEvent>()
        val eventJob = launch { vm.events.collect { events.add(it) } }

        vm.onResponseChanged("Short note")
        vm.submitForGrading()
        assertTrue(vm.uiState.value.isValidationError)
        assertFalse(vm.uiState.value.canRecoverWithServerRetry)

        val essay = "Governments should invest in rapid transit alongside green urban belts to improve livability and reduce commute times."
        vm.onResponseChanged(essay)
        vm.submitForGrading()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canRecoverWithServerRetry)
        assertTrue(vm.uiState.value.canResumeTimerAfterError)
        assertFalse(vm.uiState.value.isTimerRunning)
        assertEquals(essay, vm.uiState.value.responseText)
        assertEquals(0, bff.gradedCount)

        vm.dismissErrorAndResume()
        assertTrue(vm.uiState.value.isTimerRunning)
        assertNull(vm.uiState.value.errorMessage)

        bff.failNextGradeWith = null
        vm.submitForGrading()
        advanceUntilIdle()

        assertEquals(1, bff.gradedCount)
        assertEquals(1, events.filterIsInstance<WritingEvent.NavigateToReport>().size)
        eventJob.cancel()
    }

    @Test
    fun speakingRecoveryAndReportMistakeLog_preserveTranscriptAndSyncUpgrades() = runTest {
        val (coordinator, prefs, attempts, promptRepo, bff) = createAuthenticatedHarness()
        val speech = FakeSpeechController()
        bff.failNextGradeWith = BffApiException.NetworkUnavailable("Offline test")

        val speakingVm = SpeakingViewModel(null, promptRepo, coordinator, prefs, speech)
        advanceUntilIdle()
        speakingVm.onActiveTranscriptEdited("Yes, public speaking helps career confidence across industries.")
        speakingVm.advanceToPart2Prep()
        speakingVm.requestExit()
        assertFalse(speakingVm.uiState.value.isStageTimerRunning)
        speakingVm.dismissExitDialog()
        assertTrue(speakingVm.uiState.value.isStageTimerRunning)
        speakingVm.submitForGrading()
        advanceUntilIdle()

        assertTrue(speakingVm.uiState.value.canRecoverWithServerRetry)
        assertEquals(0, bff.gradedCount)

        bff.failNextGradeWith = null
        speakingVm.submitForGrading()
        advanceUntilIdle()
        assertEquals(1, bff.gradedCount)

        val attemptId = attempts.observeRecentAttempts().first().single().id
        val reportVm = ReportViewModel(attemptId, attempts, prefs, coordinator)
        val collectReport = launch { reportVm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(7.0, reportVm.uiState.value.attempt!!.grade.overallBand, 0.001)
        reportVm.saveAllUpgradesToMistakeLog()
        advanceUntilIdle()
        assertEquals(1, attempts.observeMistakeLog().first().size)
        assertTrue(reportVm.uiState.value.savedOriginals.contains("It is good."))
        collectReport.cancel()
    }

    @Test
    fun homeAndRewardsViewModels_keepSessionsUnlockedWithServerDashboard() = runTest {
        val (coordinator, prefs, attempts, _, _) = createAuthenticatedHarness()
        val billing = FakeBillingGateway(prefs)
        val homeVm = HomeViewModel(attempts, prefs, billing, coordinator)
        val rewardsVm = RewardsViewModel(coordinator, prefs)

        val hCollect = launch { homeVm.uiState.collect {} }
        val rCollect = launch { rewardsVm.uiState.collect {} }
        val homeEvents = mutableListOf<HomeEvent>()
        val rewardEvents = mutableListOf<RewardsEvent>()
        val hEventsJob = launch { homeVm.events.collect { homeEvents.add(it) } }
        val rEventsJob = launch { rewardsVm.events.collect { rewardEvents.add(it) } }
        advanceUntilIdle()

        prefs.markFreeWritingUsed()
        prefs.markFreeSpeakingUsed()
        advanceUntilIdle()

        homeVm.onTimedWritingClicked()
        homeVm.onSpeakingClicked()
        rewardsVm.onWritingClicked()
        rewardsVm.onSpeakingClicked()
        advanceUntilIdle()

        assertEquals(listOf(HomeEvent.NavigateToWriting, HomeEvent.NavigateToSpeaking), homeEvents)
        assertEquals(listOf(RewardsEvent.NavigateToWriting, RewardsEvent.NavigateToSpeaking), rewardEvents)

        hCollect.cancel()
        rCollect.cancel()
        hEventsJob.cancel()
        rEventsJob.cancel()
    }

    private data class Harness(
        val coordinator: BffSessionCoordinator,
        val prefs: FakePreferencesRepository,
        val attempts: FakeAttemptRepository,
        val prompts: PromptRepository,
        val bff: InMemoryBffGateway
    )

    private suspend fun createAuthenticatedHarness(): Harness {
        val prefs = FakePreferencesRepository()
        val attempts = FakeAttemptRepository()
        val bff = InMemoryBffGateway()
        val promptRepo = BffPromptRepository(bff)
        val coordinator = BffSessionCoordinator(
            bffGateway = bff,
            preferencesRepository = prefs,
            attemptRepository = attempts,
            promptRepository = promptRepo,
            tokenRef = AtomicReference(null)
        )
        val payload = coordinator.registerWithEmail("Tester", "tester@bandpilot.app", "Secret123")
        val challenge = payload.challenge!!
        coordinator.verifyEmailOtp(challenge.challengeId, challenge.devPreviewCode!!)
        return Harness(coordinator, prefs, attempts, promptRepo, bff)
    }

    private class InMemoryBffGateway : BffGateway {
        var failNextGradeWith: Throwable? = null
        var gradedCount = 0

        private var user = BffUserDto(
            authUid = "usr_test_1",
            displayName = "Shlok",
            email = "shlok@bandpilot.app",
            maskedEmail = "sh•••@bandpilot.app",
            emailVerified = false,
            phoneE164 = null,
            maskedPhone = null,
            phoneVerified = false
        )
        private var settings = UserSettingsDto()
        private var emailFactorVerified = false
        private var phoneFactorVerified = false
        private val serverAttempts = mutableListOf<AttemptDto>()
        private val serverMistakes = mutableListOf<MistakeDto>()
        private var nextAttemptId = 1L
        private var nextMistakeId = 1L

        override fun googleOAuthStartUrl(redirectUri: String) = "http://127.0.0.1:8787/api/auth/google/start"
        override suspend fun getAuthConfig() = AuthConfigDto(devLocalAuthEnabled = true)

        override suspend fun register(name: String, email: String, password: String): AuthPayloadDto {
            user = user.copy(displayName = name, email = email, emailVerified = false, phoneVerified = false)
            emailFactorVerified = false
            phoneFactorVerified = false
            return AuthPayloadDto(
                authenticated = false,
                mfaVerified = false,
                nextStep = NextAuthStepDto.VERIFY_EMAIL,
                sessionToken = "pre_email",
                authMethod = "email_password",
                user = user,
                challenge = OtpChallengeDto("chl_email", email, "111222")
            )
        }

        override suspend fun loginEmail(email: String, password: String): AuthPayloadDto {
            emailFactorVerified = user.emailVerified
            return buildFullAuthPayload("tok_email_login")
        }

        override suspend fun loginGoogleIdToken(idToken: String): AuthPayloadDto {
            user = user.copy(emailVerified = true, googleLinked = true)
            emailFactorVerified = true
            return buildFullAuthPayload("tok_google_login")
        }

        override suspend fun exchangeGoogleTicket(ticket: String) = loginGoogleIdToken(ticket)

        override suspend fun startPhoneLogin(phone: String): PhoneLoginStartResponseDto {
            return PhoneLoginStartResponseDto("chl_pl", phone, "555666")
        }

        override suspend fun verifyPhoneLogin(challengeId: String?, phone: String, code: String): AuthPayloadDto {
            user = user.copy(phoneE164 = phone, maskedPhone = phone, phoneVerified = true)
            phoneFactorVerified = true
            return buildFullAuthPayload("tok_phone_login", authMethod = "phone_otp")
        }

        override suspend fun fetchAuthMe(tokenOverride: String?) = buildFullAuthPayload(tokenOverride ?: "tok")

        override suspend fun startGoogleLink() =
            GoogleLinkStartResponseDto("http://127.0.0.1:8787/api/auth/google/start?link_token=test")

        override suspend fun sendEmailVerificationCode(email: String?): OtpChallengeDto {
            if (!email.isNullOrBlank()) {
                user = user.copy(email = email, maskedEmail = email)
            }
            return OtpChallengeDto("chl_email_2", user.email, "111222")
        }

        override suspend fun verifyEmailCode(challengeId: String?, code: String): AuthPayloadDto {
            emailFactorVerified = true
            user = user.copy(emailVerified = true)
            return buildFullAuthPayload("tok_after_email")
        }

        override suspend fun sendPhoneOtp(phone: String?): OtpChallengeDto {
            if (!phone.isNullOrBlank()) {
                user = user.copy(phoneE164 = phone, maskedPhone = phone)
            }
            return OtpChallengeDto("chl_sms", user.phoneE164, "333444")
        }

        override suspend fun verifyPhoneOtp(challengeId: String?, phone: String?, code: String): AuthPayloadDto {
            if (!phone.isNullOrBlank()) {
                user = user.copy(phoneE164 = phone, maskedPhone = phone)
            }
            user = user.copy(phoneVerified = true)
            phoneFactorVerified = true
            return buildFullAuthPayload("tok_full_mfa")
        }

        override suspend fun logout() {
            emailFactorVerified = false
            phoneFactorVerified = false
        }

        override suspend fun fetchBootstrap() = currentBootstrap()

        override suspend fun fetchPrompts() = PromptsPayloadDto(
            writingPrompts = listOf(
                WritingPrompt(
                    id = "w_t2_01",
                    taskType = WritingTaskType.TASK_2,
                    title = "Remote Work",
                    category = "Opinion",
                    durationMinutes = 40,
                    minWords = 250,
                    instruction = "Write at least 250 words.",
                    promptText = "Discuss remote work impact on modern cities."
                )
            ),
            speakingPrompts = listOf(
                SpeakingPromptSet(
                    id = "s_01",
                    title = "Learning a Skill",
                    topicTag = "Growth",
                    part1Questions = listOf("Do you like learning new skills?"),
                    part2CueCard = CueCardPrompt("Describe a skill", listOf("what it was")),
                    part3Questions = listOf("Why do adults give up?")
                )
            )
        )

        override suspend fun fetchAttemptById(attemptId: Long): AttemptResponseDto {
            val found = serverAttempts.first { it.id == attemptId }
            return AttemptResponseDto(attempt = found)
        }

        override suspend fun gradeSession(request: GradeSessionRequestDto): GradeSessionResponseDto {
            failNextGradeWith?.let { throw it }
            gradedCount += 1
            val attempt = AttemptDto(
                id = nextAttemptId++,
                authUid = user.authUid,
                module = request.module,
                promptId = request.promptId,
                promptTitle = if (request.module == ExamModule.SPEAKING) "Learning a Skill" else "Remote Work",
                responseText = request.responseText,
                wordCount = request.responseText.trim().split(Regex("\\s+")).size,
                durationSeconds = request.durationSeconds,
                grade = GradeResponseDto(
                    overallBand = 7.0,
                    criteria = CriteriaBreakdownDto(
                        taskResponse = CriterionScoreDto(7.0, "Strong focus."),
                        coherenceCohesion = CriterionScoreDto(7.0, "Clear cohesion."),
                        lexicalResource = CriterionScoreDto(6.5, "Academic range."),
                        grammarAccuracy = CriterionScoreDto(7.0, "Controlled clauses.")
                    ),
                    top3Weaknesses = listOf("Add figures", "Vary transitions", "Refine tone"),
                    sentenceUpgrades = listOf(
                        SentenceUpgradeDto("It is good.", "It yields measurable benefits.", "Stronger collocation")
                    ),
                    examinerSummary = "Well structured."
                ),
                createdAtEpochMs = System.currentTimeMillis()
            )
            serverAttempts.add(0, attempt)
            return GradeSessionResponseDto(attempt, "gemini", currentBootstrap())
        }

        override suspend fun saveMistake(request: SaveMistakeRequestDto): SaveMistakeResponseDto {
            serverMistakes.add(
                0,
                MistakeDto(
                    id = nextMistakeId++,
                    authUid = user.authUid,
                    attemptId = request.attemptId,
                    module = request.module.name,
                    criterionLabel = request.criterionLabel,
                    originalText = request.originalText,
                    upgradedBand8Text = request.upgradedBand8Text,
                    reason = request.reason,
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
            return SaveMistakeResponseDto(true, currentBootstrap())
        }

        override suspend fun saveMistakesBulk(request: BulkMistakeRequestDto): BulkMistakeResponseDto {
            request.upgrades.forEach { u ->
                saveMistake(
                    SaveMistakeRequestDto(
                        attemptId = request.attemptId,
                        module = request.module,
                        originalText = u.original,
                        upgradedBand8Text = u.upgradedBand8,
                        reason = u.reason
                    )
                )
            }
            return BulkMistakeResponseDto(request.upgrades.size, currentBootstrap())
        }

        override suspend fun deleteMistake(id: Long): OkBootstrapResponseDto {
            serverMistakes.removeAll { it.id == id }
            return OkBootstrapResponseDto(true, currentBootstrap())
        }

        override suspend fun acknowledgeAward(awardId: String) = OkBootstrapResponseDto(true, currentBootstrap())

        override suspend fun updateSettings(request: UpdateSettingsRequestDto): BootstrapPayloadDto {
            settings = settings.copy(
                targetBand = request.targetBand ?: settings.targetBand,
                isDarkTheme = request.isDarkTheme ?: settings.isDarkTheme,
                soundEffectsEnabled = request.soundEffectsEnabled ?: settings.soundEffectsEnabled
            )
            return currentBootstrap()
        }

        override suspend fun updateProfile(request: UpdateProfileRequestDto): BootstrapPayloadDto {
            user = user.copy(
                displayName = request.displayName ?: user.displayName,
                avatarDataUrl = if (request.clearAvatar) null else request.avatarDataUrl ?: user.avatarDataUrl
            )
            return currentBootstrap()
        }

        override suspend fun clearStudyData(): BootstrapPayloadDto {
            serverAttempts.clear()
            serverMistakes.clear()
            return currentBootstrap()
        }

        private fun buildFullAuthPayload(
            token: String,
            authMethod: String = "email_password"
        ): AuthPayloadDto {
            val verified = (emailFactorVerified && user.emailVerified) ||
                (phoneFactorVerified && user.phoneVerified) ||
                user.googleLinked
            return AuthPayloadDto(
                authenticated = verified,
                mfaVerified = verified,
                nextStep = if (verified) NextAuthStepDto.NONE else NextAuthStepDto.VERIFY_EMAIL,
                sessionToken = token,
                authMethod = authMethod,
                user = user
            )
        }

        private fun currentBootstrap(): BootstrapPayloadDto {
            val rewardList = if (serverAttempts.isNotEmpty()) {
                listOf(
                    DigitalRewardDto(
                        id = "first_session",
                        title = "First Step",
                        subtitle = "First mock completed",
                        requirementText = "Complete 1 mock",
                        category = "TASK",
                        visualStyle = "STAR_RING",
                        isUnlocked = true,
                        progressFraction = 1f,
                        progressLabel = "Completed"
                    )
                )
            } else {
                emptyList()
            }
            return BootstrapPayloadDto(
                user = user,
                settings = settings,
                entitlement = EntitlementDto(paywallEnabled = false, allSessionsUnlocked = true),
                dashboard = DashboardSummaryDto(
                    estimatedBand = serverAttempts.firstOrNull()?.grade?.overallBand,
                    criteriaSummary = if (serverAttempts.isEmpty()) {
                        CriteriaAverageDto(hasEvaluatedData = false)
                    } else {
                        CriteriaAverageDto(7.0, 7.0, 6.5, 7.0, hasEvaluatedData = true)
                    },
                    rewardsState = RewardDashboardDto(
                        streak = StreakSummaryDto(currentStreakDays = if (serverAttempts.isEmpty()) 0 else 1),
                        rewards = rewardList,
                        unlockedCount = rewardList.size,
                        featuredReward = rewardList.firstOrNull()
                    ),
                    totalMocksCompleted = serverAttempts.size
                ),
                attempts = serverAttempts.toList(),
                mistakes = serverMistakes.toList()
            )
        }
    }

    private class FakeAttemptRepository : AttemptRepository {
        val savedAttempts = mutableListOf<GradedAttempt>()
        private val attemptsFlow = MutableStateFlow<List<GradedAttempt>>(emptyList())
        private val mistakesFlow = MutableStateFlow<List<MistakeLogEntity>>(emptyList())

        override fun observeRecentAttempts(limit: Int): Flow<List<GradedAttempt>> = attemptsFlow
        override fun observeAttempt(attemptId: Long): Flow<GradedAttempt?> =
            attemptsFlow.map { list -> list.firstOrNull { it.id == attemptId } }
        override fun observeRecentBandScores(): Flow<List<Double>> =
            attemptsFlow.map { list -> list.map { it.grade.overallBand } }
        override fun observeMistakeLog(): Flow<List<MistakeLogEntity>> = mistakesFlow
        override fun observeSavedUpgradeOriginals(attemptId: Long): Flow<Set<String>> =
            mistakesFlow.map { list -> list.filter { it.attemptId == attemptId }.map { it.originalText }.toSet() }

        override suspend fun replaceSyncedData(
            authUid: String,
            attempts: List<GradedAttempt>,
            mistakes: List<MistakeLogEntity>
        ) {
            savedAttempts.clear()
            savedAttempts.addAll(attempts)
            attemptsFlow.value = attempts
            mistakesFlow.value = mistakes.map { it.copy(authUid = authUid) }
        }

        override suspend fun saveAttempt(
            module: ExamModule,
            promptId: String,
            promptTitle: String,
            responseText: String,
            wordCount: Int,
            durationSeconds: Int,
            grade: GradeResponseDto,
            createdAtEpochMs: Long
        ): Long {
            val id = (savedAttempts.size + 1).toLong()
            val item = GradedAttempt(id, module, promptId, promptTitle, responseText, wordCount, durationSeconds, grade, createdAtEpochMs)
            savedAttempts.add(item)
            attemptsFlow.value = savedAttempts.toList()
            return id
        }

        override suspend fun saveUpgradeToMistakeLog(
            attemptId: Long,
            module: ExamModule,
            upgrade: SentenceUpgradeDto,
            createdAtEpochMs: Long
        ): Boolean {
            val id = (mistakesFlow.value.size + 1).toLong()
            mistakesFlow.value = mistakesFlow.value + MistakeLogEntity(
                id = id,
                authUid = "",
                attemptId = attemptId,
                module = module.name,
                criterionLabel = "Band 8+ Rewrite",
                originalText = upgrade.original,
                upgradedBand8Text = upgrade.upgradedBand8,
                reason = upgrade.reason,
                createdAtEpochMs = createdAtEpochMs
            )
            return true
        }

        override suspend fun deleteMistake(id: Long) {
            mistakesFlow.value = mistakesFlow.value.filterNot { it.id == id }
        }

        override suspend fun clearAllStudyData() {
            savedAttempts.clear()
            attemptsFlow.value = emptyList()
            mistakesFlow.value = emptyList()
        }
    }

    private class FakePreferencesRepository : UserPreferencesRepository {
        override val entitlementState = MutableStateFlow(UserEntitlementState())
        override suspend fun markFreeWritingUsed() {
            entitlementState.value = entitlementState.value.copy(freeWritingUsed = true)
        }
        override suspend fun markFreeSpeakingUsed() {
            entitlementState.value = entitlementState.value.copy(freeSpeakingUsed = true)
        }
        override suspend fun setExamPassUnlocked(unlocked: Boolean) {
            entitlementState.value = entitlementState.value.copy(examPassUnlocked = unlocked)
        }
        override suspend fun setDebugMockPurchaseEnabled(enabled: Boolean) {
            entitlementState.value = entitlementState.value.copy(debugMockPurchaseEnabled = enabled)
        }
        override suspend fun setDarkTheme(isDark: Boolean) {
            entitlementState.value = entitlementState.value.copy(isDarkTheme = isDark)
        }
        override suspend fun setSoundEffectsEnabled(enabled: Boolean) {
            entitlementState.value = entitlementState.value.copy(soundEffectsEnabled = enabled)
        }
        override suspend fun setTargetBand(band: Double) {
            entitlementState.value = entitlementState.value.copy(targetBand = band)
        }
        override suspend fun applyAuthSession(
            sessionToken: String,
            mfaVerified: Boolean,
            nextStep: NextAuthStepDto,
            authMethod: String,
            user: BffUserDto
        ) {
            entitlementState.value = entitlementState.value.copy(
                authUid = user.authUid,
                sessionToken = sessionToken,
                mfaVerified = mfaVerified,
                nextAuthStep = nextStep,
                authMethod = authMethod,
                emailVerified = user.emailVerified,
                phoneVerified = user.phoneVerified,
                phoneNumber = user.phoneE164,
                googleLinked = user.googleLinked,
                signedInName = user.displayName,
                signedInEmail = user.email,
                profilePhotoPath = user.avatarDataUrl
            )
        }

        override suspend fun applyServerSettings(user: BffUserDto, settings: UserSettingsDto) {
            entitlementState.value = entitlementState.value.copy(
                authUid = user.authUid,
                emailVerified = user.emailVerified,
                phoneVerified = user.phoneVerified,
                phoneNumber = user.phoneE164,
                googleLinked = user.googleLinked,
                signedInName = user.displayName,
                signedInEmail = user.email,
                profilePhotoPath = user.avatarDataUrl,
                targetBand = settings.targetBand,
                isDarkTheme = settings.isDarkTheme,
                soundEffectsEnabled = settings.soundEffectsEnabled
            )
        }

        override suspend fun signOutUser() {
            entitlementState.value = UserEntitlementState(
                isDarkTheme = entitlementState.value.isDarkTheme,
                soundEffectsEnabled = entitlementState.value.soundEffectsEnabled
            )
        }

        override suspend fun setRecoveryPromptDismissed(dismissed: Boolean) {
            entitlementState.value = entitlementState.value.copy(recoveryPromptDismissed = dismissed)
        }

        override suspend fun resetFreeTrialsForDebug() {
            entitlementState.value = UserEntitlementState()
        }
    }

    private class FakeBillingGateway(
        private val prefs: FakePreferencesRepository
    ) : BillingGateway {
        override val productInfo: StateFlow<BillingProductInfo> = MutableStateFlow(BillingProductInfo())
        override val isSdkConfigured: Boolean = true
        override fun initialize() = Unit
        override suspend fun refreshProductInfo() = Unit
        override suspend fun refreshEntitlement() = Unit
        override suspend fun purchaseExamPass(activity: android.app.Activity) = BillingOutcome.Unlocked
        override suspend fun restorePurchases() = BillingOutcome.Unlocked
        override suspend fun toggleDebugMockPurchase(enabled: Boolean) {
            prefs.setDebugMockPurchaseEnabled(enabled)
        }
        override suspend fun simulateDebugRestore(): BillingOutcome {
            prefs.setDebugMockPurchaseEnabled(true)
            return BillingOutcome.Unlocked
        }
        override suspend fun resetDebugTrials() {
            prefs.resetFreeTrialsForDebug()
        }
    }

    private class FakeSpeechController : SpeechCaptureController {
        override val state = MutableStateFlow(SpeechCaptureState(isServiceAvailable = true, hasMicPermission = true))
        override fun refreshCapabilities() = Unit
        override fun startListening() {
            state.value = state.value.copy(isListening = true)
        }
        override fun stopListening() {
            state.value = state.value.copy(isListening = false)
        }
        override fun setTranscriptText(text: String) {
            state.value = state.value.copy(committedText = text, partialText = "")
        }
        override fun clearTranscript() {
            state.value = state.value.copy(committedText = "", partialText = "")
        }
        override fun release() = Unit
    }
}
