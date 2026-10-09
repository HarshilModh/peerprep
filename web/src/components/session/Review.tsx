import { useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../../api/client";
import { queryKeys } from "../../lib/queryKeys";
import type { FeedbackViewDto, RoundDto, SessionDto } from "../../api/types";
import { Button, Card, DifficultyBadge, ErrorText, SectionTitle, Spinner } from "../ui";
import { ChatIcon, ClipboardIcon, FlagIcon, LightbulbIcon, SparklesIcon, StarIcon } from "../icons";
import { Block, Prompt } from "./QuestionPanel";
import { Pad } from "./Pad";

export function SessionReview({ session }: { session: SessionDto }) {
  return (
    <div className="grid gap-6 lg:grid-cols-5">
      <div className="space-y-6 lg:col-span-3">
        {session.rounds.map((round) => (
          <RoundRecap key={round.number} session={session} round={round} />
        ))}
        {session.rounds.length === 0 && (
          <Card className="p-6 text-sm text-muted">This session ended before any round started.</Card>
        )}
      </div>
      <div className="lg:col-span-2">
        <div className="lg:sticky lg:top-24">
          <FeedbackSection session={session} />
        </div>
      </div>
    </div>
  );
}

function RoundRecap({ session, round }: { session: SessionDto; round: RoundDto }) {
  const question = round.question;
  return (
    <Card className="overflow-hidden">
      <div className="flex items-center justify-between gap-3 border-b border-line px-5 py-3.5">
        <p className="text-sm font-medium">
          Round {round.number}{" "}
          <span className="text-muted">
            · {round.youAreCandidate ? "you answered" : `${session.partnerDisplayName} answered`}
          </span>
        </p>
        {question && <DifficultyBadge difficulty={question.difficulty} />}
      </div>
      {question ? (
        <div className="space-y-4 p-5">
          <h3 className="text-lg font-semibold">{question.title}</h3>
          <Prompt text={question.prompt} />
          <Block icon={<ClipboardIcon size={15} />} title="Rubric" collapsible>
            <BulletList items={question.rubric} />
          </Block>
          <Block icon={<LightbulbIcon size={15} />} title="Hints" collapsible>
            <BulletList items={question.hints} />
          </Block>
          <Block icon={<FlagIcon size={15} />} title="Follow-ups to practise" collapsible>
            <BulletList items={question.followUps} />
          </Block>
        </div>
      ) : (
        <p className="p-5 text-sm text-muted">No question was assigned for this round.</p>
      )}
      <div className="border-t border-line bg-surface-2/30">
        <p className="px-5 pt-3 text-xs font-medium tracking-wide text-muted uppercase">Pad</p>
        <Pad sessionId={session.id} round={round.number} topic={session.topic} language={session.language} live={false} />
      </div>
    </Card>
  );
}

function BulletList({ items }: { items: string[] }) {
  return (
    <ul className="space-y-1.5">
      {items.map((item) => (
        <li key={item} className="flex gap-2 text-sm text-muted">
          <span className="mt-2 h-1 w-1 shrink-0 rounded-full bg-brand-400" />
          {item}
        </li>
      ))}
    </ul>
  );
}

function FeedbackSection({ session }: { session: SessionDto }) {
  const queryClient = useQueryClient();
  const { data: view } = useQuery({
    queryKey: queryKeys.feedback(session.id),
    queryFn: () => api<FeedbackViewDto>(`/sessions/${session.id}/feedback`),
    refetchInterval: (query) => {
      const data = query.state.data;
      if (!data) return false;
      if (data.youSubmitted && !data.partnerSubmitted) return 5_000;
      return data.synthesisStatus === "PENDING" ? 8_000 : false;
    },
  });
  const [rating, setRating] = useState(0);
  const [hover, setHover] = useState(0);
  const [strengths, setStrengths] = useState("");
  const [improvements, setImprovements] = useState("");

  const submit = useMutation({
    mutationFn: () =>
      api<void>(`/sessions/${session.id}/feedback`, {
        method: "POST",
        body: JSON.stringify({ rating, strengths, improvements }),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.feedback(session.id) });
      queryClient.invalidateQueries({ queryKey: queryKeys.stats });
    },
  });

  if (session.status !== "COMPLETED") return null;
  if (!view) {
    return (
      <Card className="flex h-48 items-center justify-center text-muted">
        <Spinner />
      </Card>
    );
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    submit.mutate();
  }

  if (!view.youSubmitted) {
    return (
      <Card glow className="p-6">
        <SectionTitle icon={<ChatIcon size={14} />} title="Feedback" />
        <form onSubmit={onSubmit} className="space-y-5">
          <div>
            <span className="label">How did {session.partnerDisplayName} do as a candidate?</span>
            <div className="flex gap-1" onMouseLeave={() => setHover(0)}>
              {[1, 2, 3, 4, 5].map((value) => (
                <button
                  key={value}
                  type="button"
                  onClick={() => setRating(value)}
                  onMouseEnter={() => setHover(value)}
                  aria-label={`${value} star${value > 1 ? "s" : ""}`}
                  className="p-0.5"
                >
                  <StarIcon
                    size={28}
                    className={`transition-colors ${
                      value <= (hover || rating) ? "fill-amber-400 text-amber-400" : "text-line-strong"
                    }`}
                  />
                </button>
              ))}
            </div>
          </div>
          <div>
            <label className="label" htmlFor="strengths">
              What went well
            </label>
            <textarea
              id="strengths"
              className="field"
              rows={3}
              placeholder="e.g. Clarified edge cases up front, clean O(n) solution…"
              value={strengths}
              onChange={(e) => setStrengths(e.target.value)}
              required
            />
          </div>
          <div>
            <label className="label" htmlFor="improvements">
              What to work on
            </label>
            <textarea
              id="improvements"
              className="field"
              rows={3}
              placeholder="e.g. Test with an example before saying you're done…"
              value={improvements}
              onChange={(e) => setImprovements(e.target.value)}
              required
            />
          </div>
          <ErrorText error={submit.error} />
          <Button type="submit" variant="primary" className="w-full" disabled={rating === 0} loading={submit.isPending}>
            {rating === 0 ? "Pick a rating" : "Submit feedback"}
          </Button>
          <p className="text-center text-xs text-muted">
            Feedback unlocks for both of you once you've both submitted.
          </p>
        </form>
      </Card>
    );
  }

  if (!view.partnerSubmitted) {
    return (
      <Card className="flex flex-col items-center p-8 text-center">
        <Spinner size={22} />
        <p className="mt-4 font-medium">Feedback sent ✓</p>
        <p className="mt-1 text-sm text-muted">
          {session.partnerDisplayName}'s feedback for you unlocks as soon as they submit theirs.
        </p>
      </Card>
    );
  }

  return (
    <div className="space-y-6">
      {view.received && (
        <Card className="p-6">
          <SectionTitle icon={<ChatIcon size={14} />} title={`From ${session.partnerDisplayName}`} />
          <div className="flex gap-0.5">
            {[1, 2, 3, 4, 5].map((value) => (
              <StarIcon
                key={value}
                size={20}
                className={value <= view.received!.rating ? "fill-amber-400 text-amber-400" : "text-line-strong"}
              />
            ))}
          </div>
          <div className="mt-4 space-y-4 text-sm">
            <div>
              <p className="text-xs font-semibold tracking-wide text-emerald-300 uppercase">Went well</p>
              <p className="mt-1 leading-relaxed text-fg/90">{view.received.strengths}</p>
            </div>
            <div>
              <p className="text-xs font-semibold tracking-wide text-amber-300 uppercase">Work on</p>
              <p className="mt-1 leading-relaxed text-fg/90">{view.received.improvements}</p>
            </div>
          </div>
        </Card>
      )}
      {view.synthesisStatus === "COMPLETED" && (
        <Card glow className="p-6">
          <SectionTitle icon={<SparklesIcon size={14} />} title="AI debrief" />
          <p className="text-sm leading-relaxed text-fg/90">{view.summary}</p>
          {view.actionItems && (
            <pre className="mt-4 rounded-xl bg-surface-2 p-4 font-sans text-sm leading-relaxed whitespace-pre-wrap text-fg/90 ring-1 ring-line">
              {view.actionItems}
            </pre>
          )}
        </Card>
      )}
      {view.synthesisStatus === "PENDING" && (
        <Card className="flex items-center gap-3 p-5 text-sm text-muted">
          <Spinner size={16} /> Generating your AI debrief…
        </Card>
      )}
    </div>
  );
}
