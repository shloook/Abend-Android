import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

export type WritingTaskType = "TASK_1" | "TASK_2";

export interface ChartSummary {
  unitNote: string;
  headers: string[];
  rows: string[][];
}

export interface WritingPrompt {
  id: string;
  taskType: WritingTaskType;
  title: string;
  category: string;
  durationMinutes: number;
  minWords: number;
  instruction: string;
  promptText: string;
  chartSummary?: ChartSummary | null;
}

export interface CueCardPrompt {
  topic: string;
  bullets: string[];
}

export interface SpeakingPromptSet {
  id: string;
  title: string;
  topicTag: string;
  part1Questions: string[];
  part2CueCard: CueCardPrompt;
  part3Questions: string[];
}

export function loadInitialPromptsSeed(): {
  writingPrompts: WritingPrompt[];
  speakingPrompts: SpeakingPromptSet[];
} {
  const currentDir = dirname(fileURLToPath(import.meta.url));
  const dataDir = resolve(currentDir, "..", "..", "data", "prompts");
  const writingPrompts = JSON.parse(
    readFileSync(resolve(dataDir, "writing_prompts.json"), "utf8")
  ) as WritingPrompt[];
  const speakingPrompts = JSON.parse(
    readFileSync(resolve(dataDir, "speaking_prompts.json"), "utf8")
  ) as SpeakingPromptSet[];
  return { writingPrompts, speakingPrompts };
}

export function buildServerWritingPromptText(prompt: WritingPrompt): string {
  const chart = prompt.chartSummary;
  const tableSummary = chart
    ? `\nData Summary (${chart.unitNote}):\n${chart.headers.join(" | ")}\n${chart.rows
        .map((row) => row.join(" | "))
        .join("\n")}`
    : "";
  return `${prompt.title}\n${prompt.promptText}\n${prompt.instruction}${tableSummary}`;
}

export function buildServerSpeakingPromptText(set: SpeakingPromptSet): string {
  return [
    `${set.title} (${set.topicTag})`,
    "Part 1 Questions:",
    ...set.part1Questions.map((q, idx) => `${idx + 1}. ${q}`),
    `Part 2 Cue Card: ${set.part2CueCard.topic}`,
    ...set.part2CueCard.bullets.map((b) => `- ${b}`),
    "Part 3 Questions:",
    ...set.part3Questions.map((q, idx) => `${idx + 1}. ${q}`)
  ].join("\n");
}
