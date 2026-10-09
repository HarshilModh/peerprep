export type Topic = "ALGORITHMS" | "SYSTEM_DESIGN" | "BEHAVIORAL" | "SQL" | "FRONTEND";
export type Difficulty = "EASY" | "MEDIUM" | "HARD";
export type ProgrammingLanguage =
  | "JAVA"
  | "PYTHON"
  | "JAVASCRIPT"
  | "TYPESCRIPT"
  | "CPP"
  | "GO"
  | "OTHER";

export const TOPICS: Topic[] = ["ALGORITHMS", "SYSTEM_DESIGN", "BEHAVIORAL", "SQL", "FRONTEND"];
export const DIFFICULTIES: Difficulty[] = ["EASY", "MEDIUM", "HARD"];
export const LANGUAGES: ProgrammingLanguage[] = [
  "JAVA",
  "PYTHON",
  "JAVASCRIPT",
  "TYPESCRIPT",
  "CPP",
  "GO",
  "OTHER",
];
/** Mirrors Topic.isLanguageAgnostic() on the backend: language is ignored when pairing. */
export const LANGUAGE_AGNOSTIC_TOPICS: Topic[] = ["SYSTEM_DESIGN", "BEHAVIORAL", "SQL"];

export interface UserDto {
  id: string;
  email: string;
  displayName: string;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  user: UserDto;
}

export interface PreferencesDto {
  topic: Topic;
  difficulty: Difficulty;
  language: ProgrammingLanguage;
  timezone: string;
  windowStart: string;
  windowEnd: string;
}

export type MatchingState = "IDLE" | "WAITING" | "MATCHED" | "EXPIRED";
export type SearchTier = "EXACT" | "ADJACENT" | "BROAD";

export interface QueueEntryDto {
  id: string;
  topic: Topic;
  difficulty: Difficulty;
  language: ProgrammingLanguage;
  status: string;
  joinedAt: string;
}

export interface MatchingStatusDto {
  state: MatchingState;
  entry: QueueEntryDto | null;
  sessionId: string | null;
  searchTier: SearchTier | null;
  nextWideningAt: string | null;
}

export interface JoinQueueRequest {
  topic: Topic;
  difficulty: Difficulty;
  language: ProgrammingLanguage;
}

export interface TopicStats {
  topic: Topic;
  waiting: number;
  typicalWaitSeconds: number | null;
}

export interface QueueStatsDto {
  topics: TopicStats[];
}

export type SessionStatus = "PENDING_ACCEPT" | "ACTIVE" | "COMPLETED" | "CANCELLED" | "NO_SHOW";
export type Role = "INTERVIEWER" | "CANDIDATE";

export interface QuestionDto {
  id: string;
  topic: Topic;
  difficulty: Difficulty;
  title: string;
  prompt: string;
  detailsVisible: boolean;
  hints: string[];
  rubric: string[];
  followUps: string[];
}

export interface RoundDto {
  number: number;
  youAreCandidate: boolean;
  /** null = locked (your own upcoming round) or no question available */
  question: QuestionDto | null;
}

export interface SessionDto {
  id: string;
  partnerId: string;
  partnerDisplayName: string;
  topic: Topic;
  difficulty: Difficulty;
  language: ProgrammingLanguage;
  status: SessionStatus;
  acceptDeadline: string;
  youAccepted: boolean;
  partnerAccepted: boolean;
  partnerOnline: boolean;
  startedAt: string | null;
  endedAt: string | null;
  createdAt: string;
  currentRound: number | null;
  roundStartedAt: string | null;
  roundDurationSeconds: number;
  yourRole: Role | null;
  rounds: RoundDto[];
}

export interface PadDto {
  round: number;
  content: string;
  version: number;
  updatedAt: string | null;
  editable: boolean;
}

export interface FeedbackViewDto {
  youSubmitted: boolean;
  partnerSubmitted: boolean;
  received: { rating: number; strengths: string; improvements: string } | null;
  synthesisStatus: "PENDING" | "COMPLETED" | "SYNTHESIS_FAILED" | null;
  summary: string | null;
  actionItems: string | null;
}

export interface UserStatsDto {
  completedSessions: number;
  averageRatingReceived: number | null;
  feedbackGiven: number;
}

export interface RealtimeEvent {
  type: string;
  sessionId: string;
}
