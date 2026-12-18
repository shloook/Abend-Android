package com.bandpilot.app.data.remote

import com.bandpilot.app.data.local.GradedAttempt
import com.bandpilot.app.data.local.MistakeLogEntity
import com.bandpilot.app.data.prompts.SpeakingPromptSet
import com.bandpilot.app.data.prompts.WritingPrompt
import com.bandpilot.app.data.rewards.CriteriaDashboardSummary
import com.bandpilot.app.data.rewards.DashboardSummarySnapshot
import com.bandpilot.app.data.rewards.DigitalReward
import com.bandpilot.app.data.rewards.RewardCategory
import com.bandpilot.app.data.rewards.RewardDashboardState
import com.bandpilot.app.data.rewards.RewardVisualStyle
import com.bandpilot.app.data.rewards.StreakSummary
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class NextAuthStepDto {
    NONE,
    VERIFY_EMAIL,
    VERIFY_EMAIL_MFA,
    ENROLL_PHONE_OTP,
    VERIFY_PHONE_OTP
}

@Serializable
data class AuthConfigDto(
    val paywallEnabled: Boolean = false,
    val googleOAuthConfigured: Boolean = false,
    val devLocalAuthEnabled: Boolean = false,
    val mfaPolicy: String = "SINGLE_PRIMARY_METHOD_WITH_OPTIONAL_RECOVERY"
)

@Serializable
data class BffUserDto(
    val authUid: String,
    val displayName: String,
    val email: String? = null,
    val maskedEmail: String? = null,
    val emailVerified: Boolean = false,
    val phoneE164: String? = null,
    val maskedPhone: String? = null,
    val phoneVerified: Boolean = false,
    val googleLinked: Boolean = false,
    val avatarDataUrl: String? = null
)

@Serializable
data class OtpChallengeDto(
    val challengeId: String,
    val destination: String? = null,
    val devPreviewCode: String? = null
)

@Serializable
data class AuthPayloadDto(
    val authenticated: Boolean = false,
    val mfaVerified: Boolean = false,
    val nextStep: NextAuthStepDto = NextAuthStepDto.VERIFY_EMAIL,
    val sessionToken: String,
    val authMethod: String,
    val user: BffUserDto,
    val challenge: OtpChallengeDto? = null
)

@Serializable
data class RegisterRequestDto(
    val name: String,
    val email: String,
    val password: String
)

@Serializable
data class EmailLoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class GoogleIdLoginRequestDto(
    val idToken: String
)

@Serializable
data class GoogleTicketExchangeRequestDto(
    val ticket: String
)

@Serializable
data class PhoneLoginStartRequestDto(
    val phone: String
)

@Serializable
data class PhoneLoginStartResponseDto(
    val challengeId: String,
    val maskedPhone: String? = null,
    val devPreviewCode: String? = null
)

@Serializable
data class PhoneLoginVerifyRequestDto(
    val challengeId: String? = null,
    val phone: String,
    val code: String
)

@Serializable
data class EmailSendRequestDto(
    val email: String? = null
)

@Serializable
data class OtpVerifyRequestDto(
    val challengeId: String? = null,
    val code: String
)

@Serializable
data class GoogleLinkStartResponseDto(
    val authorizeUrl: String
)

@Serializable
data class PhoneSendRequestDto(
    val phone: String? = null
)

@Serializable
data class PhoneVerifyRequestDto(
    val challengeId: String? = null,
    val phone: String? = null,
    val code: String
)

@Serializable
data class UserSettingsDto(
    val targetBand: Double = 7.5,
    val isDarkTheme: Boolean = true,
    val soundEffectsEnabled: Boolean = true
)

@Serializable
data class EntitlementDto(
    val paywallEnabled: Boolean = false,
    val allSessionsUnlocked: Boolean = true
)

@Serializable
data class DigitalRewardDto(
    val id: String,
    val title: String,
    val subtitle: String,
    val requirementText: String,
    val category: String,
    val visualStyle: String,
    val isUnlocked: Boolean,
    val progressFraction: Float,
    val progressLabel: String,
    val unlockedAtEpochMs: Long? = null
)

@Serializable
data class StreakSummaryDto(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val activeToday: Boolean = false
)

@Serializable
data class RewardDashboardDto(
    val streak: StreakSummaryDto = StreakSummaryDto(),
    val rewards: List<DigitalRewardDto> = emptyList(),
    val unlockedCount: Int = 0,
    val featuredReward: DigitalRewardDto? = null
)

@Serializable
data class CriteriaAverageDto(
    val taskResponse: Double? = null,
    val cohesion: Double? = null,
    val lexical: Double? = null,
    val grammar: Double? = null,
    val hasEvaluatedData: Boolean = false
)

@Serializable
data class AttemptResponseDto(
    val attempt: AttemptDto
)

@Serializable
data class DashboardSummaryDto(
    val estimatedBand: Double? = null,
    val criteriaSummary: CriteriaAverageDto = CriteriaAverageDto(),
    val rewardsState: RewardDashboardDto = RewardDashboardDto(),
    val newlyUnlockedReward: DigitalRewardDto? = null,
    val writingTrendBars: List<Float> = emptyList(),
    val speakingTrendBars: List<Float> = emptyList(),
    val totalMocksCompleted: Int = 0,
    val writingMocksCount: Int = 0,
    val speakingMocksCount: Int = 0,
    val latestWritingBand: Double? = null,
    val latestSpeakingBand: Double? = null,
    val latestAttemptDurationSec: Int = 0
)

@Serializable
data class AttemptDto(
    val id: Long,
    val authUid: String,
    val module: ExamModule,
    val promptId: String,
    val promptTitle: String,
    val responseText: String,
    val wordCount: Int,
    val durationSeconds: Int,
    val grade: GradeResponseDto,
    val createdAtEpochMs: Long
)

@Serializable
data class MistakeDto(
    val id: Long,
    val authUid: String,
    val attemptId: Long,
    val module: String,
    val criterionLabel: String,
    val originalText: String,
    val upgradedBand8Text: String,
    val reason: String,
    val createdAtEpochMs: Long
)

@Serializable
data class BootstrapPayloadDto(
    val user: BffUserDto,
    val settings: UserSettingsDto = UserSettingsDto(),
    val entitlement: EntitlementDto = EntitlementDto(),
    val dashboard: DashboardSummaryDto = DashboardSummaryDto(),
    val attempts: List<AttemptDto> = emptyList(),
    val mistakes: List<MistakeDto> = emptyList()
)

@Serializable
data class PromptsPayloadDto(
    val writingPrompts: List<WritingPrompt> = emptyList(),
    val speakingPrompts: List<SpeakingPromptSet> = emptyList()
)

@Serializable
data class GradeSessionRequestDto(
    val module: ExamModule,
    val promptId: String,
    val responseText: String,
    val durationSeconds: Int
)

@Serializable
data class GradeSessionResponseDto(
    val attempt: AttemptDto,
    val gradingSource: String = "gemini",
    val bootstrap: BootstrapPayloadDto
)

@Serializable
data class SaveMistakeRequestDto(
    val attemptId: Long,
    val module: ExamModule,
    val criterionLabel: String = "Band 8+ Rewrite",
    val originalText: String,
    val upgradedBand8Text: String,
    val reason: String
)

@Serializable
data class SaveMistakeResponseDto(
    val inserted: Boolean = false,
    val bootstrap: BootstrapPayloadDto
)

@Serializable
data class BulkMistakeRequestDto(
    val attemptId: Long,
    val module: ExamModule,
    val upgrades: List<SentenceUpgradeDto>
)

@Serializable
data class BulkMistakeResponseDto(
    val insertedCount: Int = 0,
    val bootstrap: BootstrapPayloadDto
)

@Serializable
data class OkBootstrapResponseDto(
    val ok: Boolean = true,
    val bootstrap: BootstrapPayloadDto
)

@Serializable
data class UpdateSettingsRequestDto(
    val targetBand: Double? = null,
    val isDarkTheme: Boolean? = null,
    val soundEffectsEnabled: Boolean? = null
)

@Serializable
data class UpdateProfileRequestDto(
    val displayName: String? = null,
    val avatarDataUrl: String? = null,
    val clearAvatar: Boolean = false
)

@Serializable
data class BffErrorDto(
    val error: String? = null,
    val errorCode: String? = null,
    val nextStep: NextAuthStepDto? = null
)

fun DigitalRewardDto.toDomain(): DigitalReward = DigitalReward(
    id = id,
    title = title,
    subtitle = subtitle,
    requirementText = requirementText,
    category = runCatching { RewardCategory.valueOf(category) }.getOrDefault(RewardCategory.TASK),
    visualStyle = runCatching { RewardVisualStyle.valueOf(visualStyle) }.getOrDefault(RewardVisualStyle.STAR_RING),
    isUnlocked = isUnlocked,
    progressFraction = progressFraction.coerceIn(0f, 1f),
    progressLabel = progressLabel,
    unlockedAtEpochMs = unlockedAtEpochMs
)

fun DashboardSummaryDto.toDomain(): DashboardSummarySnapshot = DashboardSummarySnapshot(
    estimatedBand = estimatedBand?.let { BandScoreMath.roundToHalfBand(it) },
    criteriaSummary = CriteriaDashboardSummary(
        taskResponse = criteriaSummary.taskResponse?.let { BandScoreMath.roundToHalfBand(it) },
        cohesion = criteriaSummary.cohesion?.let { BandScoreMath.roundToHalfBand(it) },
        lexical = criteriaSummary.lexical?.let { BandScoreMath.roundToHalfBand(it) },
        grammar = criteriaSummary.grammar?.let { BandScoreMath.roundToHalfBand(it) },
        hasEvaluatedData = criteriaSummary.hasEvaluatedData
    ),
    rewardsState = RewardDashboardState(
        streak = StreakSummary(
            currentStreakDays = rewardsState.streak.currentStreakDays,
            longestStreakDays = rewardsState.streak.longestStreakDays,
            activeToday = rewardsState.streak.activeToday
        ),
        rewards = rewardsState.rewards.map { it.toDomain() }
    ),
    newlyUnlockedReward = newlyUnlockedReward?.toDomain(),
    writingTrendBars = writingTrendBars,
    speakingTrendBars = speakingTrendBars,
    totalMocksCompleted = totalMocksCompleted,
    writingMocksCount = writingMocksCount,
    speakingMocksCount = speakingMocksCount,
    latestWritingBand = latestWritingBand?.let { BandScoreMath.roundToHalfBand(it) },
    latestSpeakingBand = latestSpeakingBand?.let { BandScoreMath.roundToHalfBand(it) },
    latestAttemptDurationSec = latestAttemptDurationSec
)

fun AttemptDto.toDomain(): GradedAttempt = GradedAttempt(
    id = id,
    module = module,
    promptId = promptId,
    promptTitle = promptTitle,
    responseText = responseText,
    wordCount = wordCount,
    durationSeconds = durationSeconds,
    grade = grade.copy(
        overallBand = BandScoreMath.roundToHalfBand(grade.overallBand),
        criteria = grade.criteria.copy(
            taskResponse = grade.criteria.taskResponse.copy(
                score = BandScoreMath.roundToHalfBand(grade.criteria.taskResponse.score)
            ),
            coherenceCohesion = grade.criteria.coherenceCohesion.copy(
                score = BandScoreMath.roundToHalfBand(grade.criteria.coherenceCohesion.score)
            ),
            lexicalResource = grade.criteria.lexicalResource.copy(
                score = BandScoreMath.roundToHalfBand(grade.criteria.lexicalResource.score)
            ),
            grammarAccuracy = grade.criteria.grammarAccuracy.copy(
                score = BandScoreMath.roundToHalfBand(grade.criteria.grammarAccuracy.score)
            )
        )
    ),
    createdAtEpochMs = createdAtEpochMs
)

fun MistakeDto.toEntity(): MistakeLogEntity = MistakeLogEntity(
    id = id,
    authUid = authUid,
    attemptId = attemptId,
    module = module,
    criterionLabel = criterionLabel,
    originalText = originalText,
    upgradedBand8Text = upgradedBand8Text,
    reason = reason,
    createdAtEpochMs = createdAtEpochMs
)
