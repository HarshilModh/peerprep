import { useMutation, useQueryClient } from "@tanstack/react-query";
import { api } from "../../api/client";
import { queryKeys } from "../../lib/queryKeys";
import { useNow } from "../../hooks/useNow";
import type { SessionDto } from "../../api/types";
import { TOPIC_LABEL, clock, secondsUntil } from "../../lib/format";
import { Avatar, Button, Card, ErrorText } from "../ui";
import { CheckIcon, ClockIcon, SwapIcon, TopicIcon, VideoIcon } from "../icons";
import { Block, LockedQuestion, Prompt, QuestionPanel } from "./QuestionPanel";
import { Pad } from "./Pad";

export function InterviewRoom({ session }: { session: SessionDto }) {
  const queryClient = useQueryClient();
  const now = useNow();
  const round = session.currentRound ?? 1;
  const role = session.yourRole ?? "CANDIDATE";
  const current = session.rounds.find((r) => r.number === round);
  const next = session.rounds.find((r) => r.number === round + 1);
  const isLastRound = round >= session.rounds.length;

  const remaining = session.roundStartedAt
    ? secondsUntil(session.roundStartedAt, now) + session.roundDurationSeconds
    : session.roundDurationSeconds;
  const overtime = remaining < 0;

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: queryKeys.session(session.id) });
    queryClient.invalidateQueries({ queryKey: queryKeys.matchingStatus });
  };
  const swap = useMutation({
    mutationFn: () => api<SessionDto>(`/sessions/${session.id}/rounds`, { method: "POST" }),
    onSettled: refresh, // a 409 just means the partner swapped first
  });
  const finish = useMutation({
    mutationFn: () => api<SessionDto>(`/sessions/${session.id}/complete`, { method: "POST" }),
    onSettled: refresh,
  });

  return (
    <div className="animate-fade-in space-y-4">
      {/* ---- room header ---- */}
      <Card className="px-5 py-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-brand-500/15 text-brand-300 ring-1 ring-brand-500/30">
              <TopicIcon topic={session.topic} size={20} />
            </span>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="font-semibold">{TOPIC_LABEL[session.topic]} interview</h1>
                <span className="rounded-md bg-surface-3 px-2 py-0.5 text-xs text-muted ring-1 ring-line">
                  Round {round} of {session.rounds.length || 2}
                </span>
              </div>
              <p className="mt-0.5 flex items-center gap-2 text-sm text-muted">
                <Avatar name={session.partnerDisplayName} size={18} online={session.partnerOnline} />
                with {session.partnerDisplayName}
              </p>
            </div>
          </div>

          <div
            className={`flex items-center gap-2 rounded-xl px-3.5 py-2 font-mono text-lg tabular-nums ring-1 ${
              overtime ? "bg-rose-500/10 text-rose-300 ring-rose-500/25" : "bg-surface-2 text-fg ring-line"
            }`}
            title="Suggested round length"
          >
            <ClockIcon size={16} className="opacity-70" />
            {overtime ? "+" : ""}
            {clock(remaining)}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <a
              href={`https://meet.jit.si/PeerPrep-${session.id}`}
              target="_blank"
              rel="noreferrer"
              className="inline-flex h-10 items-center gap-2 rounded-xl border border-line bg-surface-2 px-4 text-sm font-medium hover:border-line-strong"
            >
              <VideoIcon size={16} /> Join call
            </a>
            {isLastRound ? (
              <Button
                variant="success"
                loading={finish.isPending}
                onClick={() => {
                  if (window.confirm("End the interview for both of you and move to feedback?")) finish.mutate();
                }}
              >
                <CheckIcon size={16} /> Finish & give feedback
              </Button>
            ) : (
              <Button variant="primary" loading={swap.isPending} onClick={() => swap.mutate()}>
                <SwapIcon size={16} /> Swap roles
              </Button>
            )}
          </div>
        </div>
      </Card>

      <RoleBanner role={role} partner={session.partnerDisplayName} />
      {(swap.isError || finish.isError) && <ErrorText error={swap.error ?? finish.error} />}

      {/* ---- workspace ---- */}
      <div className="grid gap-4 lg:grid-cols-5">
        <Card className="max-h-[calc(100vh-15rem)] overflow-y-auto lg:col-span-2">
          <QuestionPanel question={current?.question ?? null} role={role} topic={session.topic} />
          {next && (
            <div className="border-t border-line p-6">
              {next.youAreCandidate ? (
                <LockedQuestion />
              ) : (
                next.question && (
                  <Block icon={<SwapIcon size={15} />} title="Prep for your turn" subtitle="You'll ask this next" collapsible>
                    <p className="mb-2 font-medium">{next.question.title}</p>
                    <Prompt text={next.question.prompt} />
                  </Block>
                )
              )}
            </div>
          )}
        </Card>
        <Card className="flex min-h-[28rem] flex-col overflow-hidden lg:col-span-3 lg:max-h-[calc(100vh-15rem)]">
          <Pad sessionId={session.id} round={round} topic={session.topic} language={session.language} live />
        </Card>
      </div>
    </div>
  );
}

function RoleBanner({ role, partner }: { role: "INTERVIEWER" | "CANDIDATE"; partner: string }) {
  return role === "INTERVIEWER" ? (
    <div className="rounded-xl border border-sky-500/20 bg-sky-500/5 px-4 py-3 text-sm text-sky-100/90">
      <span className="font-semibold text-sky-300">You're the interviewer.</span> Present the problem,
      let {partner} drive, nudge with hints only when they're stuck, and tick the rubric as you go —
      it makes the feedback step easy.
    </div>
  ) : (
    <div className="rounded-xl border border-brand-500/25 bg-brand-500/5 px-4 py-3 text-sm text-brand-100/90">
      <span className="font-semibold text-brand-200">You're the candidate.</span> Think out loud and
      use the pad — {partner} sees every keystroke.
    </div>
  );
}
