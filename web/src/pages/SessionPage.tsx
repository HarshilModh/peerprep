import { Link, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import { queryKeys } from "../lib/queryKeys";
import { useNow } from "../hooks/useNow";
import type { SessionDto } from "../api/types";
import { DIFFICULTY_LABEL, TOPIC_LABEL, relativeDay, secondsUntil } from "../lib/format";
import { Avatar, Button, Card, CountdownRing, EmptyState, ErrorText, Spinner, StatusBadge } from "../components/ui";
import { ArrowRightIcon, CheckIcon, SwapIcon, TopicIcon, XIcon } from "../components/icons";
import { InterviewRoom } from "../components/session/InterviewRoom";
import { SessionReview } from "../components/session/Review";

export function SessionPage() {
  const { id } = useParams<{ id: string }>();
  const sessionId = id!;

  const { data: session, error } = useQuery({
    queryKey: queryKeys.session(sessionId),
    queryFn: () => api<SessionDto>(`/sessions/${sessionId}`),
    // REST is the source of truth; WS only accelerates this. Poll fast only while it matters.
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING_ACCEPT" ? 2000 : status === "ACTIVE" ? 4000 : false;
    },
  });

  if (error) {
    return (
      <Card>
        <EmptyState
          icon={<XIcon />}
          title="Session not found"
          body="It may have been removed, or it isn't one of yours."
          action={<Link to="/"><Button>Back to practice</Button></Link>}
        />
      </Card>
    );
  }
  if (!session) {
    return (
      <div className="flex h-96 items-center justify-center text-muted">
        <Spinner size={24} />
      </div>
    );
  }

  switch (session.status) {
    case "PENDING_ACCEPT":
      return <PendingAccept session={session} />;
    case "ACTIVE":
      return <InterviewRoom session={session} />;
    case "COMPLETED":
      return (
        <div className="animate-fade-in space-y-6">
          <SessionHeader session={session} />
          <SessionReview session={session} />
        </div>
      );
    default:
      return <SessionEnded session={session} />;
  }
}

function SessionHeader({ session }: { session: SessionDto }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div className="flex items-center gap-4">
        <Avatar name={session.partnerDisplayName} size={44} />
        <div>
          <h1 className="text-xl font-semibold tracking-tight">
            {TOPIC_LABEL[session.topic]} with {session.partnerDisplayName}
          </h1>
          <p className="text-sm text-muted">{relativeDay(session.createdAt)}</p>
        </div>
      </div>
      <StatusBadge status={session.status} />
    </div>
  );
}

function PendingAccept({ session }: { session: SessionDto }) {
  const queryClient = useQueryClient();
  const now = useNow(250);
  const left = Math.max(0, secondsUntil(session.acceptDeadline, now));
  const windowSeconds = Math.max(1, (new Date(session.acceptDeadline).getTime() - new Date(session.createdAt).getTime()) / 1000);

  const act = useMutation({
    mutationFn: (action: "accept" | "decline") =>
      api<SessionDto>(`/sessions/${session.id}/${action}`, { method: "POST" }),
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.session(session.id) });
      queryClient.invalidateQueries({ queryKey: queryKeys.matchingStatus });
    },
  });

  return (
    <div className="mx-auto max-w-lg animate-fade-in">
      <Card glow className="flex flex-col items-center px-8 py-10 text-center">
        <p className="text-xs font-semibold tracking-[0.2em] text-emerald-300 uppercase">Match found</p>
        <div className="mt-6 flex items-center gap-4">
          <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-500/15 text-brand-300 ring-1 ring-brand-500/30">
            <TopicIcon topic={session.topic} size={26} />
          </span>
          <SwapIcon size={18} className="text-subtle" />
          <Avatar name={session.partnerDisplayName} size={56} online={session.partnerOnline} />
        </div>
        <h1 className="mt-5 text-2xl font-bold tracking-tight">{session.partnerDisplayName}</h1>
        <p className="mt-1 text-sm text-muted">
          {TOPIC_LABEL[session.topic]} · {DIFFICULTY_LABEL[session.difficulty]} · two rounds, you each
          interview once
        </p>

        <div className="mt-8">
          <CountdownRing fraction={left / windowSeconds} tone={left < 15 ? "danger" : "brand"}>
            <span className="font-mono text-3xl font-semibold tabular-nums">{Math.ceil(left)}</span>
            <span className="text-[11px] text-muted">seconds</span>
          </CountdownRing>
        </div>

        <div className="mt-6 flex gap-6 text-sm">
          <AcceptState label="You" accepted={session.youAccepted} />
          <AcceptState label={session.partnerDisplayName} accepted={session.partnerAccepted} />
        </div>

        {session.youAccepted ? (
          <p className="mt-8 flex items-center gap-2 text-sm text-muted">
            <Spinner size={14} /> Waiting for {session.partnerDisplayName} to accept…
          </p>
        ) : (
          <div className="mt-8 flex w-full gap-3">
            <Button
              variant="secondary"
              size="lg"
              className="flex-1"
              disabled={act.isPending}
              onClick={() => act.mutate("decline")}
            >
              Decline
            </Button>
            <Button
              variant="success"
              size="lg"
              className="flex-[2]"
              loading={act.isPending && act.variables === "accept"}
              disabled={act.isPending || left <= 0}
              onClick={() => act.mutate("accept")}
            >
              <CheckIcon size={18} /> Accept & join
            </Button>
          </div>
        )}
        {act.isError && (
          <div className="mt-4 w-full">
            <ErrorText error={act.error} />
          </div>
        )}
      </Card>
    </div>
  );
}

function AcceptState({ label, accepted }: { label: string; accepted: boolean }) {
  return (
    <span className={`flex items-center gap-1.5 ${accepted ? "text-emerald-300" : "text-muted"}`}>
      {accepted ? <CheckIcon size={15} /> : <Spinner size={12} />}
      {label}
    </span>
  );
}

function SessionEnded({ session }: { session: SessionDto }) {
  const noShow = session.status === "NO_SHOW";
  return (
    <div className="mx-auto max-w-lg animate-fade-in">
      <Card>
        <EmptyState
          icon={<XIcon />}
          title={noShow ? "Match expired" : "Session cancelled"}
          body={
            noShow
              ? "Not everyone accepted within the time window. If you did accept, you've been put back in the queue with your original place in line."
              : "This session was declined. If your partner declined, you're already back in the queue — no need to rejoin."
          }
          action={
            <Link to="/">
              <Button variant="primary">
                Back to matchmaking <ArrowRightIcon size={16} />
              </Button>
            </Link>
          }
        />
      </Card>
    </div>
  );
}
