import { useEffect, useRef, useState, type ReactNode } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { queryKeys } from "../lib/queryKeys";
import { useMatchingStatus } from "../hooks/useMatchingStatus";
import { useNow } from "../hooks/useNow";
import {
  DIFFICULTIES,
  LANGUAGES,
  LANGUAGE_AGNOSTIC_TOPICS,
  TOPICS,
  type JoinQueueRequest,
  type MatchingStatusDto,
  type PreferencesDto,
  type QueueStatsDto,
  type SearchTier,
  type SessionDto,
  type Topic,
  type UserStatsDto,
} from "../api/types";
import {
  DIFFICULTY_LABEL,
  LANGUAGE_LABEL,
  TOPIC_BLURB,
  TOPIC_LABEL,
  approxDuration,
  clock,
  greeting,
  relativeDay,
  secondsUntil,
} from "../lib/format";
import { Avatar, Button, Card, EmptyState, ErrorText, SectionTitle, StatusBadge } from "../components/ui";
import {
  ArrowRightIcon,
  CheckIcon,
  ClockIcon,
  HistoryIcon,
  RadarIcon,
  SparklesIcon,
  StarIcon,
  TopicIcon,
  UsersIcon,
} from "../components/icons";

const DEFAULT_CRITERIA: JoinQueueRequest = { topic: "ALGORITHMS", difficulty: "MEDIUM", language: "JAVA" };

export function DashboardPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { data: status } = useMatchingStatus();
  const { data: stats } = useQuery({
    queryKey: queryKeys.stats,
    queryFn: () => api<UserStatsDto>("/users/me/stats"),
  });
  const { data: queueStats } = useQuery({
    queryKey: queryKeys.queueStats,
    queryFn: () => api<QueueStatsDto>("/queue-stats"),
    refetchInterval: 10_000,
  });

  // Jump into the room the moment a search turns into a match (WS or poll, whichever wins).
  // Only on the WAITING -> MATCHED transition: visiting the dashboard with an old live match
  // shows the "match found" panel instead of yanking you away.
  const previousState = useRef(status?.state);
  useEffect(() => {
    if (previousState.current === "WAITING" && status?.state === "MATCHED" && status.sessionId) {
      navigate(`/session/${status.sessionId}`);
    }
    previousState.current = status?.state;
  }, [status?.state, status?.sessionId, navigate]);

  const firstName = user?.displayName.split(" ")[0] ?? "";

  return (
    <div className="animate-fade-in space-y-8">
      <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm text-muted">{greeting()},</p>
          <h1 className="mt-0.5 text-3xl font-bold tracking-tight">{firstName} 👋</h1>
        </div>
        <div className="flex gap-3">
          <StatPill icon={<CheckIcon size={14} />} label="Sessions" value={stats?.completedSessions ?? "—"} />
          <StatPill
            icon={<StarIcon size={14} />}
            label="Avg rating"
            value={stats?.averageRatingReceived ? stats.averageRatingReceived.toFixed(1) : "—"}
          />
        </div>
      </header>

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <MatchmakingCard status={status} queueStats={queueStats} />
        </div>
        <div className="space-y-6">
          <QueueActivity queueStats={queueStats} />
          <RecentSessions />
        </div>
      </div>
    </div>
  );
}

function StatPill({ icon, label, value }: { icon: ReactNode; label: string; value: string | number }) {
  return (
    <div className="flex items-center gap-3 rounded-xl border border-line bg-surface/70 px-4 py-2.5">
      <span className="text-brand-300">{icon}</span>
      <div>
        <p className="text-[11px] tracking-wide text-muted uppercase">{label}</p>
        <p className="text-lg leading-tight font-semibold">{value}</p>
      </div>
    </div>
  );
}

function MatchmakingCard({
  status,
  queueStats,
}: {
  status: MatchingStatusDto | undefined;
  queueStats: QueueStatsDto | undefined;
}) {
  if (!status) {
    return <Card className="h-[28rem] animate-pulse" />;
  }
  if (status.state === "WAITING" && status.entry) {
    return <SearchingPanel status={status} queueStats={queueStats} />;
  }
  if (status.state === "MATCHED" && status.sessionId) {
    return <MatchFoundPanel sessionId={status.sessionId} />;
  }
  return <CriteriaPicker expired={status.state === "EXPIRED"} queueStats={queueStats} />;
}

// ------------------------------------------------------------------ picker

function CriteriaPicker({ expired, queueStats }: { expired: boolean; queueStats: QueueStatsDto | undefined }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const { data: preferences } = useQuery({
    queryKey: queryKeys.preferences,
    queryFn: () =>
      api<PreferencesDto>("/users/me/preferences").catch((e) => {
        if (e instanceof ApiError && e.status === 404) return null;
        throw e;
      }),
  });
  // Draft selection is local UI state; until the user touches it, it mirrors saved defaults.
  const [draft, setDraft] = useState<JoinQueueRequest | null>(null);
  const criteria: JoinQueueRequest =
    draft ??
    (preferences
      ? { topic: preferences.topic, difficulty: preferences.difficulty, language: preferences.language }
      : DEFAULT_CRITERIA);
  const update = (patch: Partial<JoinQueueRequest>) => setDraft({ ...criteria, ...patch });
  const languageMatters = !LANGUAGE_AGNOSTIC_TOPICS.includes(criteria.topic);

  const join = useMutation({
    mutationFn: () =>
      api<MatchingStatusDto>("/queue-entries", { method: "POST", body: JSON.stringify(criteria) }),
    onSuccess: (result) => {
      queryClient.invalidateQueries({ queryKey: queryKeys.matchingStatus });
      queryClient.invalidateQueries({ queryKey: queryKeys.queueStats });
      if (result.state === "MATCHED" && result.sessionId) navigate(`/session/${result.sessionId}`);
    },
  });

  const waitingIn = (topic: Topic) => queueStats?.topics.find((t) => t.topic === topic)?.waiting ?? 0;

  return (
    <Card glow className="p-6 sm:p-8">
      {expired && (
        <div className="mb-6 flex items-start gap-3 rounded-xl border border-amber-500/20 bg-amber-500/10 px-4 py-3 text-sm text-amber-200">
          <ClockIcon size={16} className="mt-0.5 shrink-0" />
          You were taken out of the queue because you went offline or waited too long. Jump back
          in whenever you're ready.
        </div>
      )}
      <h2 className="text-xl font-semibold tracking-tight">Start a mock interview</h2>
      <p className="mt-1 text-sm text-muted">
        You'll interview each other — one round each, roles swap halfway.
      </p>

      <div className="mt-6">
        <span className="label">Topic</span>
        <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3">
          {TOPICS.map((topic) => {
            const selected = criteria.topic === topic;
            const waiting = waitingIn(topic);
            return (
              <button
                key={topic}
                type="button"
                onClick={() => update({ topic })}
                className={`group relative rounded-xl border p-3.5 text-left transition-all ${
                  selected
                    ? "border-brand-400/70 bg-brand-500/10 ring-1 ring-brand-400/40"
                    : "border-line bg-surface-2 hover:border-line-strong"
                }`}
              >
                <div className="flex items-center justify-between">
                  <TopicIcon topic={topic} size={18} className={selected ? "text-brand-300" : "text-muted"} />
                  {waiting > 0 && (
                    <span className="flex items-center gap-1 text-[11px] font-medium text-emerald-300">
                      <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
                      {waiting} waiting
                    </span>
                  )}
                </div>
                <p className="mt-2.5 text-sm font-medium">{TOPIC_LABEL[topic]}</p>
                <p className="mt-0.5 text-xs leading-snug text-muted">{TOPIC_BLURB[topic]}</p>
              </button>
            );
          })}
        </div>
      </div>

      <div className="mt-6 grid gap-5 sm:grid-cols-2">
        <div>
          <span className="label">Difficulty</span>
          <div className="flex rounded-xl border border-line bg-surface-2 p-1">
            {DIFFICULTIES.map((difficulty) => (
              <button
                key={difficulty}
                type="button"
                onClick={() => update({ difficulty })}
                className={`flex-1 rounded-lg py-1.5 text-sm font-medium transition-colors ${
                  criteria.difficulty === difficulty
                    ? "bg-surface-3 text-fg shadow ring-1 ring-line-strong"
                    : "text-muted hover:text-fg"
                }`}
              >
                {DIFFICULTY_LABEL[difficulty]}
              </button>
            ))}
          </div>
        </div>
        <div>
          <label className="label" htmlFor="language">
            Language
          </label>
          {languageMatters ? (
            <select
              id="language"
              className="field"
              value={criteria.language}
              onChange={(e) => update({ language: e.target.value as JoinQueueRequest["language"] })}
            >
              {LANGUAGES.map((language) => (
                <option key={language} value={language}>
                  {LANGUAGE_LABEL[language]}
                </option>
              ))}
            </select>
          ) : (
            <p className="flex h-10 items-center rounded-xl border border-dashed border-line px-3 text-sm text-muted">
              Not needed for {TOPIC_LABEL[criteria.topic]}
            </p>
          )}
        </div>
      </div>

      <div className="mt-8 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <p className="flex items-center gap-2 text-xs text-muted">
          <SparklesIcon size={14} className="text-brand-300" />
          Search widens to nearby levels after 30s so you're never stuck waiting.
        </p>
        <Button variant="primary" size="lg" loading={join.isPending} onClick={() => join.mutate()}>
          Find a partner <ArrowRightIcon size={16} />
        </Button>
      </div>
      {join.isError && (
        <div className="mt-4">
          <ErrorText error={join.error} />
        </div>
      )}
    </Card>
  );
}

// ------------------------------------------------------------------ searching

const TIERS: { tier: SearchTier; title: string }[] = [
  { tier: "EXACT", title: "Exact match" },
  { tier: "ADJACENT", title: "Nearby levels" },
  { tier: "BROAD", title: "Any level" },
];

function SearchingPanel({
  status,
  queueStats,
}: {
  status: MatchingStatusDto;
  queueStats: QueueStatsDto | undefined;
}) {
  const queryClient = useQueryClient();
  const now = useNow();
  const entry = status.entry!;
  const elapsed = -secondsUntil(entry.joinedAt, now);
  const tierIndex = TIERS.findIndex((t) => t.tier === status.searchTier);
  const wideningIn = status.nextWideningAt ? Math.max(0, secondsUntil(status.nextWideningAt, now)) : null;
  const topicStats = queueStats?.topics.find((t) => t.topic === entry.topic);
  const others = Math.max(0, (topicStats?.waiting ?? 1) - 1);
  const agnostic = LANGUAGE_AGNOSTIC_TOPICS.includes(entry.topic);

  const leave = useMutation({
    mutationFn: () => api<void>("/queue-entries/current", { method: "DELETE" }),
    // A 404 means we were matched a split second ago — the refetch reveals which.
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.matchingStatus });
      queryClient.invalidateQueries({ queryKey: queryKeys.queueStats });
    },
  });

  const tierDetail: Record<SearchTier, string> = {
    EXACT: `${DIFFICULTY_LABEL[entry.difficulty]}${agnostic ? "" : ` · ${LANGUAGE_LABEL[entry.language]}`}`,
    ADJACENT: "±1 difficulty",
    BROAD: agnostic ? "Any difficulty" : "Any difficulty & language",
  };

  return (
    <Card glow className="overflow-hidden">
      <div className="relative flex flex-col items-center px-6 pt-10 pb-8 text-center">
        <div className="relative flex h-36 w-36 items-center justify-center">
          {[0, 0.8, 1.6].map((delay) => (
            <span
              key={delay}
              className="absolute inset-0 animate-radar rounded-full border border-brand-400/60"
              style={{ animationDelay: `${delay}s` }}
            />
          ))}
          <span className="relative flex h-16 w-16 items-center justify-center rounded-full bg-gradient-to-br from-brand-400 to-brand-700 shadow-xl shadow-brand-900/60">
            <TopicIcon topic={entry.topic} size={26} className="text-white" />
          </span>
        </div>
        <h2 className="mt-6 text-xl font-semibold tracking-tight">
          Finding your {TOPIC_LABEL[entry.topic]} partner…
        </h2>
        <p className="mt-1 font-mono text-3xl font-medium tabular-nums text-brand-200">{clock(elapsed)}</p>
        <p className="mt-2 text-sm text-muted">
          {others > 0
            ? `${others} other${others === 1 ? "" : "s"} in this queue`
            : "You're first in line — we'll pair you the moment someone joins"}
          {topicStats?.typicalWaitSeconds != null && ` · typical wait ${approxDuration(topicStats.typicalWaitSeconds)}`}
        </p>
      </div>

      <div className="border-t border-line bg-surface-2/50 px-6 py-5">
        <div className="grid grid-cols-3 gap-2">
          {TIERS.map(({ tier, title }, index) => {
            const reached = index <= tierIndex;
            const current = index === tierIndex;
            return (
              <div
                key={tier}
                className={`rounded-xl border px-3 py-2.5 transition-colors ${
                  current
                    ? "border-brand-400/50 bg-brand-500/10"
                    : reached
                      ? "border-line bg-surface-3/60"
                      : "border-dashed border-line"
                }`}
              >
                <div className="flex items-center gap-1.5">
                  <span
                    className={`h-1.5 w-1.5 rounded-full ${current ? "animate-pulse bg-brand-300" : reached ? "bg-brand-400/60" : "bg-subtle"}`}
                  />
                  <p className={`text-xs font-medium ${reached ? "text-fg" : "text-subtle"}`}>{title}</p>
                </div>
                <p className={`mt-1 text-[11px] ${reached ? "text-muted" : "text-subtle"}`}>{tierDetail[tier]}</p>
              </div>
            );
          })}
        </div>
        <div className="mt-4 flex items-center justify-between gap-4">
          <p className="text-xs text-muted">
            {wideningIn !== null
              ? `Widening search in ${Math.ceil(wideningIn)}s`
              : "Search fully widened — any compatible peer will do"}
          </p>
          <Button variant="ghost" size="sm" loading={leave.isPending} onClick={() => leave.mutate()}>
            Leave queue
          </Button>
        </div>
      </div>
    </Card>
  );
}

function MatchFoundPanel({ sessionId }: { sessionId: string }) {
  return (
    <Card glow className="flex flex-col items-center px-6 py-14 text-center">
      <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-emerald-500/15 text-emerald-300 ring-1 ring-emerald-500/30">
        <UsersIcon size={26} />
      </span>
      <h2 className="mt-5 text-xl font-semibold">You have a live match</h2>
      <p className="mt-1 max-w-sm text-sm text-muted">
        Your partner is waiting. Head into the room — the accept window is short.
      </p>
      <Link to={`/session/${sessionId}`} className="mt-6">
        <Button variant="success" size="lg">
          Go to session <ArrowRightIcon size={16} />
        </Button>
      </Link>
    </Card>
  );
}

// ------------------------------------------------------------------ sidebar

function QueueActivity({ queueStats }: { queueStats: QueueStatsDto | undefined }) {
  const max = Math.max(1, ...(queueStats?.topics.map((t) => t.waiting) ?? [1]));
  return (
    <Card className="p-5">
      <SectionTitle
        icon={<RadarIcon size={14} />}
        title="Live queue"
        action={
          <span className="flex items-center gap-1.5 text-[11px] text-emerald-300">
            <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-emerald-400" /> live
          </span>
        }
      />
      <ul className="space-y-3">
        {TOPICS.map((topic) => {
          const stats = queueStats?.topics.find((t) => t.topic === topic);
          const waiting = stats?.waiting ?? 0;
          return (
            <li key={topic}>
              <div className="flex items-center justify-between text-sm">
                <span className="flex items-center gap-2 text-muted">
                  <TopicIcon topic={topic} size={14} /> {TOPIC_LABEL[topic]}
                </span>
                <span className="text-xs text-muted">
                  <span className="font-semibold text-fg">{waiting}</span> waiting
                  {stats?.typicalWaitSeconds != null && ` · ${approxDuration(stats.typicalWaitSeconds)}`}
                </span>
              </div>
              <div className="mt-1.5 h-1 overflow-hidden rounded-full bg-surface-3">
                <div
                  className="h-full rounded-full bg-gradient-to-r from-brand-500 to-sky-400 transition-all duration-700"
                  style={{ width: `${(waiting / max) * 100}%` }}
                />
              </div>
            </li>
          );
        })}
      </ul>
    </Card>
  );
}

function RecentSessions() {
  const { data: sessions } = useQuery({
    queryKey: queryKeys.sessions,
    queryFn: () => api<SessionDto[]>("/sessions?page=0&size=20"),
  });
  const recent = sessions?.slice(0, 4);
  return (
    <Card className="p-5">
      <SectionTitle
        icon={<HistoryIcon size={14} />}
        title="Recent"
        action={
          <Link to="/history" className="text-xs font-medium text-brand-300 hover:text-brand-200">
            View all
          </Link>
        }
      />
      {recent && recent.length === 0 ? (
        <EmptyState icon={<UsersIcon />} title="No sessions yet" body="Your mock interviews will show up here." />
      ) : (
        <ul className="-mx-2 space-y-1">
          {recent?.map((session) => (
            <li key={session.id}>
              <Link
                to={`/session/${session.id}`}
                className="flex items-center gap-3 rounded-xl px-2 py-2 transition-colors hover:bg-surface-2"
              >
                <Avatar name={session.partnerDisplayName} size={32} />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium">{session.partnerDisplayName}</p>
                  <p className="text-xs text-muted">
                    {TOPIC_LABEL[session.topic]} · {relativeDay(session.createdAt)}
                  </p>
                </div>
                <StatusBadge status={session.status} />
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
