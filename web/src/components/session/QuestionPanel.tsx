import { useState, type ReactNode } from "react";
import type { QuestionDto, Role, Topic } from "../../api/types";
import { DifficultyBadge } from "../ui";
import {
  ChevronDownIcon,
  ClipboardIcon,
  FlagIcon,
  LightbulbIcon,
  LockIcon,
  SparklesIcon,
} from "../icons";

const CANDIDATE_TIPS: Record<Topic, string[]> = {
  ALGORITHMS: [
    "Restate the problem and ask about edge cases before coding.",
    "Say the brute force out loud, then improve it.",
    "Walk through a small example to test your code.",
  ],
  SYSTEM_DESIGN: [
    "Clarify functional and non-functional requirements first.",
    "Do a quick capacity estimate — it drives your choices.",
    "Name the trade-off every time you pick a component.",
  ],
  BEHAVIORAL: [
    "Structure it as Situation, Task, Action, Result.",
    "Say “I”, not only “we” — what did you do?",
    "Close with a measurable result and a lesson.",
  ],
  SQL: [
    "Ask about table sizes, NULLs and duplicates.",
    "Build the query up in CTEs you can explain.",
    "Mention which index would make it fast.",
  ],
  FRONTEND: [
    "Clarify the requirements and the target browsers.",
    "Think about accessibility and loading/error states.",
    "Talk about performance before you're asked.",
  ],
};

/** Renders a prompt, turning `backticks` into inline code. */
export function Prompt({ text }: { text: string }) {
  const parts = text.split(/(`[^`]+`)/g);
  return (
    <p className="prose-prompt">
      {parts.map((part, i) =>
        part.startsWith("`") && part.endsWith("`") ? <code key={i}>{part.slice(1, -1)}</code> : part,
      )}
    </p>
  );
}

export function QuestionPanel({
  question,
  role,
  topic,
}: {
  question: QuestionDto | null;
  role: Role;
  topic: Topic;
}) {
  if (!question) {
    return (
      <div className="p-6 text-sm text-muted">
        No question was assigned for this round — pick any problem you both like.
      </div>
    );
  }
  return (
    <div className="space-y-6 p-6">
      <div>
        <div className="flex flex-wrap items-center gap-2">
          <DifficultyBadge difficulty={question.difficulty} />
          {role === "INTERVIEWER" && (
            <span className="text-xs text-muted">Read this aloud or paste it to your partner</span>
          )}
        </div>
        <h2 className="mt-3 text-xl font-semibold tracking-tight">{question.title}</h2>
        <div className="mt-3">
          <Prompt text={question.prompt} />
        </div>
      </div>

      {role === "INTERVIEWER" && question.detailsVisible ? (
        <InterviewerScript question={question} />
      ) : (
        <Block icon={<SparklesIcon size={15} />} title="How to shine">
          <ul className="space-y-2">
            {CANDIDATE_TIPS[topic].map((tip) => (
              <li key={tip} className="flex gap-2 text-sm text-muted">
                <span className="mt-2 h-1 w-1 shrink-0 rounded-full bg-brand-400" />
                {tip}
              </li>
            ))}
          </ul>
        </Block>
      )}
    </div>
  );
}

function InterviewerScript({ question }: { question: QuestionDto }) {
  const [revealed, setRevealed] = useState(0);
  // Rubric ticks are scratch notes for the interviewer's own feedback — not server state.
  const [checked, setChecked] = useState<Set<number>>(new Set());
  const toggle = (i: number) =>
    setChecked((prev) => {
      const next = new Set(prev);
      if (next.has(i)) next.delete(i);
      else next.add(i);
      return next;
    });

  return (
    <>
      <Block
        icon={<LightbulbIcon size={15} />}
        title="Hints"
        subtitle="Only if they're stuck — reveal one at a time"
      >
        <ol className="space-y-2">
          {question.hints.map((hint, i) => (
            <li key={i}>
              {i < revealed ? (
                <p className="rounded-lg bg-amber-500/5 px-3 py-2 text-sm text-amber-100/90 ring-1 ring-amber-500/15">
                  <span className="mr-1.5 font-semibold text-amber-300">{i + 1}.</span>
                  {hint}
                </p>
              ) : i === revealed ? (
                <button
                  onClick={() => setRevealed(i + 1)}
                  className="w-full rounded-lg border border-dashed border-line px-3 py-2 text-left text-sm text-muted hover:border-amber-500/40 hover:text-amber-200"
                >
                  Reveal hint {i + 1}
                </button>
              ) : null}
            </li>
          ))}
        </ol>
      </Block>

      <Block
        icon={<ClipboardIcon size={15} />}
        title="What good looks like"
        subtitle={`${checked.size}/${question.rubric.length} observed`}
      >
        <ul className="space-y-1.5">
          {question.rubric.map((item, i) => (
            <li key={i}>
              <label className="flex cursor-pointer gap-2.5 rounded-lg px-2 py-1.5 text-sm hover:bg-surface-2">
                <input
                  type="checkbox"
                  checked={checked.has(i)}
                  onChange={() => toggle(i)}
                  className="mt-0.5 h-4 w-4 shrink-0 accent-brand-500"
                />
                <span className={checked.has(i) ? "text-fg" : "text-muted"}>{item}</span>
              </label>
            </li>
          ))}
        </ul>
      </Block>

      <Block icon={<FlagIcon size={15} />} title="Follow-ups" subtitle="If they finish early" collapsible>
        <ul className="space-y-2">
          {question.followUps.map((item) => (
            <li key={item} className="flex gap-2 text-sm text-muted">
              <span className="mt-2 h-1 w-1 shrink-0 rounded-full bg-brand-400" />
              {item}
            </li>
          ))}
        </ul>
      </Block>
    </>
  );
}

export function Block({
  icon,
  title,
  subtitle,
  collapsible = false,
  children,
}: {
  icon: ReactNode;
  title: string;
  subtitle?: string;
  collapsible?: boolean;
  children: ReactNode;
}) {
  const [open, setOpen] = useState(!collapsible);
  return (
    <section className="rounded-xl border border-line bg-surface-2/40">
      <button
        type="button"
        onClick={() => collapsible && setOpen(!open)}
        className={`flex w-full items-center justify-between gap-3 px-4 py-3 text-left ${collapsible ? "cursor-pointer" : "cursor-default"}`}
      >
        <span className="flex items-center gap-2 text-sm font-medium">
          <span className="text-brand-300">{icon}</span>
          {title}
        </span>
        <span className="flex items-center gap-2 text-xs text-muted">
          {subtitle}
          {collapsible && (
            <ChevronDownIcon size={15} className={`transition-transform ${open ? "rotate-180" : ""}`} />
          )}
        </span>
      </button>
      {open && <div className="px-4 pb-4">{children}</div>}
    </section>
  );
}

export function LockedQuestion() {
  return (
    <div className="flex items-center gap-3 rounded-xl border border-dashed border-line px-4 py-3 text-sm text-muted">
      <LockIcon size={16} />
      Your question stays hidden until your round starts.
    </div>
  );
}
