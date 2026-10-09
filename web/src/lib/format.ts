import type { Difficulty, ProgrammingLanguage, SessionStatus, Topic } from "../api/types";

export const TOPIC_LABEL: Record<Topic, string> = {
  ALGORITHMS: "Algorithms",
  SYSTEM_DESIGN: "System Design",
  BEHAVIORAL: "Behavioral",
  SQL: "SQL",
  FRONTEND: "Frontend",
};

export const TOPIC_BLURB: Record<Topic, string> = {
  ALGORITHMS: "Data structures & problem solving",
  SYSTEM_DESIGN: "Architecture, scale & trade-offs",
  BEHAVIORAL: "STAR stories & leadership",
  SQL: "Queries, joins & window functions",
  FRONTEND: "UI engineering & the browser",
};

export const DIFFICULTY_LABEL: Record<Difficulty, string> = {
  EASY: "Easy",
  MEDIUM: "Medium",
  HARD: "Hard",
};

export const LANGUAGE_LABEL: Record<ProgrammingLanguage, string> = {
  JAVA: "Java",
  PYTHON: "Python",
  JAVASCRIPT: "JavaScript",
  TYPESCRIPT: "TypeScript",
  CPP: "C++",
  GO: "Go",
  OTHER: "Other",
};

export const STATUS_LABEL: Record<SessionStatus, string> = {
  PENDING_ACCEPT: "Awaiting accept",
  ACTIVE: "Live",
  COMPLETED: "Completed",
  CANCELLED: "Cancelled",
  NO_SHOW: "No-show",
};

/** 75 -> "1:15", -12 -> "0:12" (callers render the sign themselves). */
export function clock(totalSeconds: number): string {
  const s = Math.abs(Math.round(totalSeconds));
  const hours = Math.floor(s / 3600);
  const minutes = Math.floor((s % 3600) / 60);
  const seconds = String(s % 60).padStart(2, "0");
  return hours > 0
    ? `${hours}:${String(minutes).padStart(2, "0")}:${seconds}`
    : `${minutes}:${seconds}`;
}

/** Rough human duration for estimates: 40 -> "~40s", 150 -> "~3 min". */
export function approxDuration(seconds: number): string {
  if (seconds < 60) return `~${Math.max(5, Math.round(seconds / 5) * 5)}s`;
  return `~${Math.round(seconds / 60)} min`;
}

export function secondsUntil(iso: string, now: number): number {
  return (new Date(iso).getTime() - now) / 1000;
}

export function relativeDay(iso: string): string {
  const date = new Date(iso);
  const days = Math.floor((Date.now() - date.getTime()) / 86_400_000);
  if (days === 0) return `Today, ${date.toLocaleTimeString([], { hour: "numeric", minute: "2-digit" })}`;
  if (days === 1) return "Yesterday";
  if (days < 7) return `${days} days ago`;
  return date.toLocaleDateString([], { month: "short", day: "numeric", year: "numeric" });
}

export function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]!.toUpperCase())
    .join("");
}

export function greeting(): string {
  const hour = new Date().getHours();
  if (hour < 12) return "Good morning";
  if (hour < 18) return "Good afternoon";
  return "Good evening";
}
