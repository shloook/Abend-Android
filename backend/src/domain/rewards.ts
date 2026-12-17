import type { AttemptRow, MistakeRow } from "../db.ts";
import { roundToHalfBand } from "./grader.ts";

export type RewardCategory = "TASK" | "GOAL" | "STREAK";

export interface DigitalRewardDto {
  id: string;
  title: string;
  subtitle: string;
  requirementText: string;
  category: RewardCategory;
  visualStyle: string;
  isUnlocked: boolean;
  progressFraction: number;
  progressLabel: string;
  unlockedAtEpochMs: number | null;
}

export interface StreakSummaryDto {
  currentStreakDays: number;
  longestStreakDays: number;
  activeToday: boolean;
}

export interface RewardDashboardDto {
  streak: StreakSummaryDto;
  rewards: DigitalRewardDto[];
  unlockedCount: number;
  featuredReward: DigitalRewardDto | null;
}

export interface CriteriaAverageDto {
  taskResponse: number | null;
  cohesion: number | null;
  lexical: number | null;
  grammar: number | null;
  hasEvaluatedData: boolean;
}

export interface DashboardSummaryDto {
  estimatedBand: number | null;
  criteriaSummary: CriteriaAverageDto;
  rewardsState: RewardDashboardDto;
  newlyUnlockedReward: DigitalRewardDto | null;
  writingTrendBars: number[];
  speakingTrendBars: number[];
  totalMocksCompleted: number;
  writingMocksCount: number;
  speakingMocksCount: number;
  latestWritingBand: number | null;
  latestSpeakingBand: number | null;
  latestAttemptDurationSec: number;
}

function dayKeyUtc(epochMs: number): string {
  return new Date(epochMs).toISOString().slice(0, 10);
}

function shiftDayKey(dayKey: string, deltaDays: number): string {
  const dt = new Date(`${dayKey}T12:00:00.000Z`);
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return dt.toISOString().slice(0, 10);
}

export function computeStreak(attemptsAsc: AttemptRow[], nowEpochMs = Date.now()): StreakSummaryDto {
  if (attemptsAsc.length === 0) {
    return { currentStreakDays: 0, longestStreakDays: 0, activeToday: false };
  }
  const activeDays = [...new Set(attemptsAsc.map((a) => dayKeyUtc(a.createdAtEpochMs)))].sort();
  const activeSet = new Set(activeDays);
  const today = dayKeyUtc(nowEpochMs);
  const yesterday = shiftDayKey(today, -1);

  let longest = 1;
  let run = 1;
  for (let i = 1; i < activeDays.length; i++) {
    if (shiftDayKey(activeDays[i - 1], 1) === activeDays[i]) {
      run += 1;
      if (run > longest) longest = run;
    } else {
      run = 1;
    }
  }

  let cursor: string | null = activeSet.has(today) ? today : activeSet.has(yesterday) ? yesterday : null;
  let current = 0;
  while (cursor && activeSet.has(cursor)) {
    current += 1;
    cursor = shiftDayKey(cursor, -1);
  }

  return {
    currentStreakDays: current,
    longestStreakDays: longest,
    activeToday: activeSet.has(today)
  };
}

function findStreakMilestoneTs(attemptsAsc: AttemptRow[], targetDays: number): number | null {
  let run = 0;
  let prevDay: string | null = null;
  for (const attempt of attemptsAsc) {
    const day = dayKeyUtc(attempt.createdAtEpochMs);
    if (prevDay === null) run = 1;
    else if (prevDay !== day) run = shiftDayKey(prevDay, 1) === day ? run + 1 : 1;
    prevDay = day;
    if (run >= targetDays) return attempt.createdAtEpochMs;
  }
  return null;
}

function targetWordsForModule(module: string): number {
  if (module === "WRITING_TASK_1") return 150;
  if (module === "WRITING_TASK_2") return 250;
  return 180;
}

export function evaluateRewardsOnServer(
  attempts: AttemptRow[],
  mistakes: MistakeRow[],
  persistedUnlocks: Map<string, number>,
  nowEpochMs = Date.now()
): RewardDashboardDto {
  const sortedAsc = [...attempts].sort((a, b) => a.createdAtEpochMs - b.createdAtEpochMs);
  const streak = computeStreak(sortedAsc, nowEpochMs);

  const firstAttempt = sortedAsc[0] ?? null;
  const firstTask1 = sortedAsc.find((a) => a.module === "WRITING_TASK_1") ?? null;
  const firstWriting =
    sortedAsc.find((a) => a.module === "WRITING_TASK_1" || a.module === "WRITING_TASK_2") ?? null;
  const firstSpeaking = sortedAsc.find((a) => a.module === "SPEAKING") ?? null;
  const dualTs =
    firstWriting && firstSpeaking ? Math.max(firstWriting.createdAtEpochMs, firstSpeaking.createdAtEpochMs) : null;
  const dualModulesDone = (firstWriting ? 1 : 0) + (firstSpeaking ? 1 : 0);
  const fifthAttempt = sortedAsc[4] ?? null;

  const wordGoalAttempt = sortedAsc.find((a) => a.wordCount >= targetWordsForModule(a.module)) ?? null;
  const bestWordProgress = sortedAsc.reduce(
    (best, a) => Math.max(best, Math.min(1, a.wordCount / targetWordsForModule(a.module))),
    0
  );

  const band7Attempt = sortedAsc.find((a) => a.grade.overall_band >= 7.0) ?? null;
  const band8Attempt = sortedAsc.find((a) => a.grade.overall_band >= 8.0) ?? null;
  const peakBand = sortedAsc.reduce((m, a) => Math.max(m, a.grade.overall_band), 0);
  const grammar75Attempt = sortedAsc.find((a) => a.grade.criteria.grammar_accuracy.score >= 7.5) ?? null;
  const peakGrammar = sortedAsc.reduce((m, a) => Math.max(m, a.grade.criteria.grammar_accuracy.score), 0);

  const sortedMistakesAsc = [...mistakes].sort((a, b) => a.createdAtEpochMs - b.createdAtEpochMs);

  const rewards: DigitalRewardDto[] = [
    {
      id: "first_session",
      title: "First Ignition",
      subtitle: "Completed your first AI mock",
      requirementText: "Finish 1 Writing or Speaking session",
      category: "TASK",
      visualStyle: "STAR_RING",
      isUnlocked: firstAttempt !== null,
      progressFraction: firstAttempt ? 1 : 0,
      progressLabel: `${Math.min(1, sortedAsc.length)} of 1 session`,
      unlockedAtEpochMs: firstAttempt?.createdAtEpochMs ?? persistedUnlocks.get("first_session") ?? null
    },
    {
      id: "writing_finisher",
      title: "Essay Crafter",
      subtitle: "Timed Writing mock completed",
      requirementText: "Submit 1 Task 1 or Task 2 response",
      category: "TASK",
      visualStyle: "NIB_CREST",
      isUnlocked: firstWriting !== null,
      progressFraction: firstWriting ? 1 : 0,
      progressLabel: firstWriting ? "1 of 1 completed" : "0 of 1 completed",
      unlockedAtEpochMs: firstWriting?.createdAtEpochMs ?? persistedUnlocks.get("writing_finisher") ?? null
    },
    {
      id: "task1_analyst",
      title: "Data Analyst",
      subtitle: "Academic visual summary mastered",
      requirementText: "Complete 1 Writing Task 1 chart/table mock",
      category: "TASK",
      visualStyle: "CHART_COMPASS",
      isUnlocked: firstTask1 !== null,
      progressFraction: firstTask1 ? 1 : 0,
      progressLabel: firstTask1 ? "1 of 1 completed" : "0 of 1 completed",
      unlockedAtEpochMs: firstTask1?.createdAtEpochMs ?? persistedUnlocks.get("task1_analyst") ?? null
    },
    {
      id: "speaking_finisher",
      title: "Voice Fluent",
      subtitle: "Full 3-part Speaking mock",
      requirementText: "Complete Part 1, Cue Card & Part 3",
      category: "TASK",
      visualStyle: "WAVE_HEXAGON",
      isUnlocked: firstSpeaking !== null,
      progressFraction: firstSpeaking ? 1 : 0,
      progressLabel: firstSpeaking ? "1 of 1 completed" : "0 of 1 completed",
      unlockedAtEpochMs: firstSpeaking?.createdAtEpochMs ?? persistedUnlocks.get("speaking_finisher") ?? null
    },
    {
      id: "all_rounder",
      title: "Dual Mastery",
      subtitle: "Trained across Writing & Speaking",
      requirementText: "Complete at least 1 Writing and 1 Speaking mock",
      category: "TASK",
      visualStyle: "BALANCE_SCALE",
      isUnlocked: dualTs !== null,
      progressFraction: Math.min(1, dualModulesDone / 2),
      progressLabel: `${dualModulesDone} of 2 modules`,
      unlockedAtEpochMs: dualTs ?? persistedUnlocks.get("all_rounder") ?? null
    },
    {
      id: "five_sessions",
      title: "Momentum 5",
      subtitle: "Built real exam stamina",
      requirementText: "Complete 5 graded Writing or Speaking mocks",
      category: "TASK",
      visualStyle: "MARATHON_TORCH",
      isUnlocked: fifthAttempt !== null,
      progressFraction: Math.min(1, sortedAsc.length / 5),
      progressLabel: `${Math.min(5, sortedAsc.length)} of 5 mocks`,
      unlockedAtEpochMs: fifthAttempt?.createdAtEpochMs ?? persistedUnlocks.get("five_sessions") ?? null
    },
    {
      id: "word_goal_master",
      title: "Word Target",
      subtitle: "Met full target response length",
      requirementText: "Reach 150 words (T1), 250 (T2), or 180 (Spk)",
      category: "GOAL",
      visualStyle: "WORD_LAUREL",
      isUnlocked: wordGoalAttempt !== null,
      progressFraction: wordGoalAttempt ? 1 : bestWordProgress,
      progressLabel: wordGoalAttempt
        ? `Goal hit (${wordGoalAttempt.wordCount} words)`
        : `${Math.round(bestWordProgress * 100)}% best length`,
      unlockedAtEpochMs: wordGoalAttempt?.createdAtEpochMs ?? persistedUnlocks.get("word_goal_master") ?? null
    },
    {
      id: "band_7_club",
      title: "Band 7.0+ Club",
      subtitle: "High-band academic performance",
      requirementText: "Score Band 7.0 or above on any mock",
      category: "GOAL",
      visualStyle: "BAND_CROWN",
      isUnlocked: band7Attempt !== null,
      progressFraction: Math.min(1, peakBand / 7.0),
      progressLabel: band7Attempt ? `Peak Band ${peakBand.toFixed(1)}` : `Best ${peakBand.toFixed(1)} / 7.0`,
      unlockedAtEpochMs: band7Attempt?.createdAtEpochMs ?? persistedUnlocks.get("band_7_club") ?? null
    },
    {
      id: "band_8_elite",
      title: "Band 8.0+ Elite",
      subtitle: "Very good user command achieved",
      requirementText: "Score Band 8.0 or above on any mock",
      category: "GOAL",
      visualStyle: "BAND_DIAMOND",
      isUnlocked: band8Attempt !== null,
      progressFraction: Math.min(1, peakBand / 8.0),
      progressLabel: band8Attempt ? `Peak Band ${peakBand.toFixed(1)}` : `Best ${peakBand.toFixed(1)} / 8.0`,
      unlockedAtEpochMs: band8Attempt?.createdAtEpochMs ?? persistedUnlocks.get("band_8_elite") ?? null
    },
    {
      id: "precision_grammar",
      title: "Clean Grammar",
      subtitle: "High syntactic accuracy",
      requirementText: "Reach 7.5+ in Grammatical Range & Accuracy",
      category: "GOAL",
      visualStyle: "PRECISION_SEAL",
      isUnlocked: grammar75Attempt !== null,
      progressFraction: Math.min(1, peakGrammar / 7.5),
      progressLabel: grammar75Attempt ? `Best ${peakGrammar.toFixed(1)} Grammar` : `Best ${peakGrammar.toFixed(1)} / 7.5`,
      unlockedAtEpochMs: grammar75Attempt?.createdAtEpochMs ?? persistedUnlocks.get("precision_grammar") ?? null
    },
    {
      id: "streak_3_days",
      title: "3-Day Streak",
      subtitle: "Consistent 3-day brain cadence",
      requirementText: "Complete at least 1 mock on 3 consecutive days",
      category: "STREAK",
      visualStyle: "STREAK_INTERLOCK",
      isUnlocked: streak.longestStreakDays >= 3,
      progressFraction: Math.min(1, streak.longestStreakDays / 3),
      progressLabel: `${Math.min(3, streak.longestStreakDays)} of 3 days`,
      unlockedAtEpochMs: findStreakMilestoneTs(sortedAsc, 3) ?? persistedUnlocks.get("streak_3_days") ?? null
    },
    {
      id: "streak_7_days",
      title: "7-Day Focus",
      subtitle: "Unbroken weekly training streak",
      requirementText: "Train on 7 consecutive calendar days",
      category: "STREAK",
      visualStyle: "STREAK_SHIELD",
      isUnlocked: streak.longestStreakDays >= 7,
      progressFraction: Math.min(1, streak.longestStreakDays / 7),
      progressLabel: `${Math.min(7, streak.longestStreakDays)} of 7 days`,
      unlockedAtEpochMs: findStreakMilestoneTs(sortedAsc, 7) ?? persistedUnlocks.get("streak_7_days") ?? null
    },
    {
      id: "streak_14_days",
      title: "14-Day Cadence",
      subtitle: "Two-week IELTS discipline",
      requirementText: "Train on 14 consecutive calendar days",
      category: "STREAK",
      visualStyle: "STREAK_FLAME",
      isUnlocked: streak.longestStreakDays >= 14,
      progressFraction: Math.min(1, streak.longestStreakDays / 14),
      progressLabel: `${Math.min(14, streak.longestStreakDays)} of 14 days`,
      unlockedAtEpochMs: findStreakMilestoneTs(sortedAsc, 14) ?? persistedUnlocks.get("streak_14_days") ?? null
    },
    {
      id: "streak_30_days",
      title: "30-Day Mastery",
      subtitle: "Monthly unstoppable study rhythm",
      requirementText: "Train on 30 consecutive calendar days",
      category: "STREAK",
      visualStyle: "STREAK_NOVA",
      isUnlocked: streak.longestStreakDays >= 30,
      progressFraction: Math.min(1, streak.longestStreakDays / 30),
      progressLabel: `${Math.min(30, streak.longestStreakDays)} of 30 days`,
      unlockedAtEpochMs: findStreakMilestoneTs(sortedAsc, 30) ?? persistedUnlocks.get("streak_30_days") ?? null
    },
    {
      id: "mistake_collector",
      title: "Rewrite Curator",
      subtitle: "Saved 3 Band 8+ sentence upgrades",
      requirementText: "Save 3 upgrades to your Mistake Log",
      category: "GOAL",
      visualStyle: "UPGRADE_GEM",
      isUnlocked: mistakes.length >= 3,
      progressFraction: Math.min(1, mistakes.length / 3),
      progressLabel: `${Math.min(3, mistakes.length)} of 3 saved`,
      unlockedAtEpochMs: sortedMistakesAsc[2]?.createdAtEpochMs ?? persistedUnlocks.get("mistake_collector") ?? null
    },
    {
      id: "lexicon_vault",
      title: "Lexicon Vault",
      subtitle: "Built a deep Band 8+ rewrite bank",
      requirementText: "Save 10 upgrades to your Mistake Log",
      category: "GOAL",
      visualStyle: "LEXICON_CREST",
      isUnlocked: mistakes.length >= 10,
      progressFraction: Math.min(1, mistakes.length / 10),
      progressLabel: `${Math.min(10, mistakes.length)} of 10 saved`,
      unlockedAtEpochMs: sortedMistakesAsc[9]?.createdAtEpochMs ?? persistedUnlocks.get("lexicon_vault") ?? null
    }
  ];

  const unlockedCount = rewards.filter((r) => r.isUnlocked).length;
  const featuredReward =
    [...rewards].reverse().find((r) => r.isUnlocked) ?? rewards.find((r) => r.id === "streak_3_days") ?? rewards[0] ?? null;

  return { streak, rewards, unlockedCount, featuredReward };
}

export function buildDashboardSummary(
  attemptsDesc: AttemptRow[],
  mistakes: MistakeRow[],
  persistedUnlocks: Map<string, number>,
  acknowledgedAwardIds: Set<string>,
  nowEpochMs = Date.now()
): DashboardSummaryDto {
  const scores = attemptsDesc.slice(0, 10).map((a) => a.grade.overall_band);
  const estimatedBand =
    scores.length === 0 ? null : roundToHalfBand(scores.reduce((s, v) => s + v, 0) / scores.length);

  const avg = (sel: (a: AttemptRow) => number): number =>
    roundToHalfBand(attemptsDesc.reduce((s, a) => s + sel(a), 0) / attemptsDesc.length);

  const criteriaSummary: CriteriaAverageDto =
    attemptsDesc.length === 0
      ? { taskResponse: null, cohesion: null, lexical: null, grammar: null, hasEvaluatedData: false }
      : {
          taskResponse: avg((a) => a.grade.criteria.task_response.score),
          cohesion: avg((a) => a.grade.criteria.coherence_cohesion.score),
          lexical: avg((a) => a.grade.criteria.lexical_resource.score),
          grammar: avg((a) => a.grade.criteria.grammar_accuracy.score),
          hasEvaluatedData: true
        };

  const rewardsState = evaluateRewardsOnServer(attemptsDesc, mistakes, persistedUnlocks, nowEpochMs);
  const newlyUnlockedReward =
    rewardsState.rewards.find((r) => r.isUnlocked && !acknowledgedAwardIds.has(r.id)) ?? null;

  const writingAttempts = attemptsDesc.filter(
    (a) => a.module === "WRITING_TASK_1" || a.module === "WRITING_TASK_2"
  );
  const speakingAttempts = attemptsDesc.filter((a) => a.module === "SPEAKING");

  return {
    estimatedBand,
    criteriaSummary,
    rewardsState,
    newlyUnlockedReward,
    writingTrendBars: writingAttempts.slice(0, 8).reverse().map((a) => a.grade.overall_band / 9.0),
    speakingTrendBars: speakingAttempts.slice(0, 8).reverse().map((a) => a.grade.overall_band / 9.0),
    totalMocksCompleted: attemptsDesc.length,
    writingMocksCount: writingAttempts.length,
    speakingMocksCount: speakingAttempts.length,
    latestWritingBand: writingAttempts[0]?.grade.overall_band ?? null,
    latestSpeakingBand: speakingAttempts[0]?.grade.overall_band ?? null,
    latestAttemptDurationSec: attemptsDesc[0]?.durationSeconds ?? 0
  };
}
