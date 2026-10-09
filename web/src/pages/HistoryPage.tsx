import { useState, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/client";
import { queryKeys } from "../lib/queryKeys";
import type { SessionDto, SessionStatus, UserStatsDto } from "../api/types";
import { TOPIC_LABEL, relativeDay } from "../lib/format";
import { Avatar, Button, Card, EmptyState, StatusBadge } from "../components/ui";
import { ArrowRightIcon, ChatIcon, CheckIcon, HistoryIcon, StarIcon, TopicIcon } from "../components/icons";

type Filter = "ALL" | "COMPLETED" | "OTHER";

export function HistoryPage() {
  const [filter, setFilter] = useState<Filter>("ALL");
  const { data: stats } = useQuery({
    queryKey: queryKeys.stats,
    queryFn: () => api<UserStatsDto>("/users/me/stats"),
  });
  const { data: sessions } = useQuery({
    queryKey: queryKeys.sessions,
    queryFn: () => api<SessionDto[]>("/sessions?page=0&size=50"),
  });

  const completed = new Set<SessionStatus>(["COMPLETED"]);
  const shown = sessions?.filter((s) =>
    filter === "ALL" ? true : filter === "COMPLETED" ? completed.has(s.status) : !completed.has(s.status),
  );

  return (
    <div className="animate-fade-in space-y-8">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">History</h1>
        <p className="mt-1 text-sm text-muted">Every mock interview you've been matched into.</p>
      </div>

      <section className="grid gap-4 sm:grid-cols-3">
        <StatCard icon={<CheckIcon size={18} />} label="Completed sessions" value={stats?.completedSessions ?? "—"} />
        <StatCard
          icon={<StarIcon size={18} />}
          label="Average rating received"
          value={stats?.averageRatingReceived ? `${stats.averageRatingReceived.toFixed(1)} / 5` : "—"}
        />
        <StatCard icon={<ChatIcon size={18} />} label="Feedback given" value={stats?.feedbackGiven ?? "—"} />
      </section>

      <Card className="overflow-hidden">
        <div className="flex items-center justify-between gap-4 border-b border-line px-5 py-3">
          <h2 className="text-sm font-semibold">Sessions</h2>
          <div className="flex rounded-lg border border-line bg-surface-2 p-0.5 text-xs">
            {(["ALL", "COMPLETED", "OTHER"] as Filter[]).map((value) => (
              <button
                key={value}
                onClick={() => setFilter(value)}
                className={`rounded-md px-3 py-1 font-medium transition-colors ${
                  filter === value ? "bg-surface-3 text-fg" : "text-muted hover:text-fg"
                }`}
              >
                {value === "ALL" ? "All" : value === "COMPLETED" ? "Completed" : "Didn't happen"}
              </button>
            ))}
          </div>
        </div>
        {shown && shown.length === 0 ? (
          <EmptyState
            icon={<HistoryIcon />}
            title="Nothing here yet"
            body="Join the queue and your sessions will be listed here, with questions and feedback."
            action={
              <Link to="/">
                <Button variant="primary">
                  Find a partner <ArrowRightIcon size={16} />
                </Button>
              </Link>
            }
          />
        ) : (
          <ul className="divide-y divide-line">
            {shown?.map((session) => {
              const questions = session.rounds
                .map((r) => r.question?.title)
                .filter((title): title is string => !!title);
              return (
                <li key={session.id}>
                  <Link
                    to={`/session/${session.id}`}
                    className="flex items-center gap-4 px-5 py-4 transition-colors hover:bg-surface-2/60"
                  >
                    <Avatar name={session.partnerDisplayName} size={40} />
                    <div className="min-w-0 flex-1">
                      <p className="flex items-center gap-2 font-medium">
                        {session.partnerDisplayName}
                        <span className="flex items-center gap-1 text-xs font-normal text-muted">
                          <TopicIcon topic={session.topic} size={13} /> {TOPIC_LABEL[session.topic]}
                        </span>
                      </p>
                      <p className="mt-0.5 truncate text-sm text-muted">
                        {questions.length > 0 ? questions.join(" · ") : relativeDay(session.createdAt)}
                      </p>
                    </div>
                    <div className="hidden text-right text-xs text-muted sm:block">
                      {relativeDay(session.createdAt)}
                    </div>
                    <StatusBadge status={session.status} />
                  </Link>
                </li>
              );
            })}
          </ul>
        )}
      </Card>
    </div>
  );
}

function StatCard({ icon, label, value }: { icon: ReactNode; label: string; value: number | string }) {
  return (
    <Card className="p-5">
      <div className="flex items-center gap-3">
        <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-500/10 text-brand-300 ring-1 ring-brand-500/20">
          {icon}
        </span>
        <div>
          <p className="text-xs text-muted">{label}</p>
          <p className="text-2xl font-bold tracking-tight">{value}</p>
        </div>
      </div>
    </Card>
  );
}
