// Single source of truth for query keys; useRealtimeEvents invalidates these on WS events.
export const queryKeys = {
  matchingStatus: ["matching", "status"] as const,
  queueStats: ["matching", "queue-stats"] as const,
  preferences: ["users", "me", "preferences"] as const,
  stats: ["users", "me", "stats"] as const,
  sessions: ["sessions"] as const,
  session: (id: string) => ["sessions", id] as const,
  feedback: (id: string) => ["sessions", id, "feedback"] as const,
  pad: (id: string, round: number) => ["sessions", id, "pads", round] as const,
  questions: (topic: string | null, difficulty: string | null) =>
    ["questions", topic, difficulty] as const,
};
