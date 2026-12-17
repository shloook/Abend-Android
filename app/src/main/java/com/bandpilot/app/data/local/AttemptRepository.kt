package com.bandpilot.app.data.local

import com.bandpilot.app.data.remote.CriteriaBreakdownDto
import com.bandpilot.app.data.remote.CriterionScoreDto
import com.bandpilot.app.data.remote.ExamModule
import com.bandpilot.app.data.remote.GradeResponseDto
import com.bandpilot.app.data.remote.SentenceUpgradeDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class GradedAttempt(
    val id: Long,
    val module: ExamModule,
    val promptId: String,
    val promptTitle: String,
    val responseText: String,
    val wordCount: Int,
    val durationSeconds: Int,
    val grade: GradeResponseDto,
    val createdAtEpochMs: Long
)

interface AttemptRepository {
    fun observeRecentAttempts(limit: Int = 25): Flow<List<GradedAttempt>>
    fun observeAttempt(attemptId: Long): Flow<GradedAttempt?>
    fun observeRecentBandScores(): Flow<List<Double>>
    fun observeMistakeLog(): Flow<List<MistakeLogEntity>>
    fun observeSavedUpgradeOriginals(attemptId: Long): Flow<Set<String>>
    suspend fun replaceSyncedData(
        authUid: String,
        attempts: List<GradedAttempt>,
        mistakes: List<MistakeLogEntity>
    ) = Unit
    suspend fun saveAttempt(
        module: ExamModule,
        promptId: String,
        promptTitle: String,
        responseText: String,
        wordCount: Int,
        durationSeconds: Int,
        grade: GradeResponseDto,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ): Long
    suspend fun saveUpgradeToMistakeLog(
        attemptId: Long,
        module: ExamModule,
        upgrade: SentenceUpgradeDto,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ): Boolean
    suspend fun deleteMistake(id: Long)
    suspend fun clearAllStudyData() = Unit
}

class RoomAttemptRepository(
    private val attemptDao: AttemptDao,
    private val mistakeLogDao: MistakeLogDao,
    private val bffCacheSyncDao: BffCacheSyncDao? = null
) : AttemptRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    override fun observeRecentAttempts(limit: Int): Flow<List<GradedAttempt>> =
        attemptDao.observeRecent(limit).map { rows -> rows.map { it.toDomain() } }

    override fun observeAttempt(attemptId: Long): Flow<GradedAttempt?> =
        attemptDao.observeById(attemptId).map { it?.toDomain() }

    override fun observeRecentBandScores(): Flow<List<Double>> =
        attemptDao.observeRecentScores()

    override fun observeMistakeLog(): Flow<List<MistakeLogEntity>> =
        mistakeLogDao.observeAll()

    override fun observeSavedUpgradeOriginals(attemptId: Long): Flow<Set<String>> =
        mistakeLogDao.observeSavedOriginalsForAttempt(attemptId).map { it.toSet() }

    override suspend fun replaceSyncedData(
        authUid: String,
        attempts: List<GradedAttempt>,
        mistakes: List<MistakeLogEntity>
    ) {
        val attemptEntities = attempts.map { it.toEntity(authUid) }
        val mistakeEntities = mistakes.map { it.copy(authUid = authUid) }
        if (bffCacheSyncDao != null) {
            bffCacheSyncDao.replaceSyncedData(
                attemptDao = attemptDao,
                mistakeLogDao = mistakeLogDao,
                attempts = attemptEntities,
                mistakes = mistakeEntities
            )
        } else {
            mistakeLogDao.deleteAll()
            attemptDao.deleteAll()
            if (attemptEntities.isNotEmpty()) {
                attemptDao.insertAll(attemptEntities)
            }
            if (mistakeEntities.isNotEmpty()) {
                mistakeLogDao.insertAll(mistakeEntities)
            }
        }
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
        val entity = GradedAttempt(
            id = 0L,
            module = module,
            promptId = promptId,
            promptTitle = promptTitle,
            responseText = responseText,
            wordCount = wordCount,
            durationSeconds = durationSeconds,
            grade = grade,
            createdAtEpochMs = createdAtEpochMs
        ).toEntity(authUid = "")
        return attemptDao.insert(entity)
    }

    override suspend fun saveUpgradeToMistakeLog(
        attemptId: Long,
        module: ExamModule,
        upgrade: SentenceUpgradeDto,
        createdAtEpochMs: Long
    ): Boolean {
        if (mistakeLogDao.exists(attemptId, upgrade.original)) {
            return false
        }
        mistakeLogDao.insert(
            MistakeLogEntity(
                attemptId = attemptId,
                module = module.name,
                criterionLabel = "Band 8+ Rewrite",
                originalText = upgrade.original,
                upgradedBand8Text = upgrade.upgradedBand8,
                reason = upgrade.reason,
                createdAtEpochMs = createdAtEpochMs
            )
        )
        return true
    }

    override suspend fun deleteMistake(id: Long) {
        mistakeLogDao.deleteById(id)
    }

    override suspend fun clearAllStudyData() {
        mistakeLogDao.deleteAll()
        attemptDao.deleteAll()
    }

    private fun GradedAttempt.toEntity(authUid: String): AttemptEntity = AttemptEntity(
        id = id,
        authUid = authUid,
        module = module.name,
        promptId = promptId,
        promptTitle = promptTitle,
        responseText = responseText,
        wordCount = wordCount,
        durationSeconds = durationSeconds,
        overallBand = grade.overallBand,
        taskResponseScore = grade.criteria.taskResponse.score,
        taskResponseFeedback = grade.criteria.taskResponse.feedback,
        coherenceScore = grade.criteria.coherenceCohesion.score,
        coherenceFeedback = grade.criteria.coherenceCohesion.feedback,
        lexicalScore = grade.criteria.lexicalResource.score,
        lexicalFeedback = grade.criteria.lexicalResource.feedback,
        grammarScore = grade.criteria.grammarAccuracy.score,
        grammarFeedback = grade.criteria.grammarAccuracy.feedback,
        topWeaknessesJson = json.encodeToString(grade.top3Weaknesses),
        sentenceUpgradesJson = json.encodeToString(grade.sentenceUpgrades),
        examinerSummary = grade.examinerSummary,
        createdAtEpochMs = createdAtEpochMs
    )

    private fun AttemptEntity.toDomain(): GradedAttempt {
        val parsedModule = runCatching { ExamModule.valueOf(module) }.getOrDefault(ExamModule.WRITING_TASK_2)
        val weaknesses = runCatching { json.decodeFromString<List<String>>(topWeaknessesJson) }
            .getOrDefault(emptyList())
        val upgrades = runCatching { json.decodeFromString<List<SentenceUpgradeDto>>(sentenceUpgradesJson) }
            .getOrDefault(emptyList())

        return GradedAttempt(
            id = id,
            module = parsedModule,
            promptId = promptId,
            promptTitle = promptTitle,
            responseText = responseText,
            wordCount = wordCount,
            durationSeconds = durationSeconds,
            grade = GradeResponseDto(
                overallBand = overallBand,
                criteria = CriteriaBreakdownDto(
                    taskResponse = CriterionScoreDto(taskResponseScore, taskResponseFeedback),
                    coherenceCohesion = CriterionScoreDto(coherenceScore, coherenceFeedback),
                    lexicalResource = CriterionScoreDto(lexicalScore, lexicalFeedback),
                    grammarAccuracy = CriterionScoreDto(grammarScore, grammarFeedback)
                ),
                top3Weaknesses = weaknesses,
                sentenceUpgrades = upgrades,
                examinerSummary = examinerSummary
            ),
            createdAtEpochMs = createdAtEpochMs
        )
    }
}
