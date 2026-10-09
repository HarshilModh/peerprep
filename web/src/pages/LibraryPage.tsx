import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/client";
import { queryKeys } from "../lib/queryKeys";
import { DIFFICULTIES, TOPICS, type Difficulty, type QuestionDto, type Topic } from "../api/types";
import { DIFFICULTY_LABEL, TOPIC_LABEL } from "../lib/format";
import { Card, DifficultyBadge, EmptyState, Spinner } from "../components/ui";
import { BookIcon, ChevronDownIcon, ClipboardIcon, FlagIcon, LightbulbIcon, TopicIcon } from "../components/icons";
import { Block, Prompt } from "../components/session/QuestionPanel";

/** Solo prep: browse the same bank the interview room draws from, with the interviewer's script. */
export function LibraryPage() {
  const [topic, setTopic] = useState<Topic>("ALGORITHMS");
  const [difficulty, setDifficulty] = useState<Difficulty | null>(null);

  const { data: questions, isLoading } = useQuery({
    queryKey: queryKeys.questions(topic, difficulty),
    queryFn: () => {
      const params = new URLSearchParams({ topic });
      if (difficulty) params.set("difficulty", difficulty);
      return api<QuestionDto[]>(`/questions?${params}`);
    },
  });

  return (
    <div className="animate-fade-in space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Question library</h1>
        <p className="mt-1 text-sm text-muted">
          Warm up solo, or study the interviewer's side: every question comes with hints, a rubric
          and follow-ups.
        </p>
      </div>

      <div className="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
        <div className="flex flex-wrap gap-2">
          {TOPICS.map((t) => (
            <button
              key={t}
              onClick={() => setTopic(t)}
              className={`flex items-center gap-2 rounded-xl border px-3.5 py-2 text-sm font-medium transition-colors ${
                topic === t
                  ? "border-brand-400/60 bg-brand-500/10 text-fg"
                  : "border-line bg-surface-2 text-muted hover:text-fg"
              }`}
            >
              <TopicIcon topic={t} size={15} /> {TOPIC_LABEL[t]}
            </button>
          ))}
        </div>
        <div className="flex rounded-xl border border-line bg-surface-2 p-1 text-sm">
          {[null, ...DIFFICULTIES].map((d) => (
            <button
              key={d ?? "ALL"}
              onClick={() => setDifficulty(d)}
              className={`rounded-lg px-3 py-1 font-medium transition-colors ${
                difficulty === d ? "bg-surface-3 text-fg" : "text-muted hover:text-fg"
              }`}
            >
              {d ? DIFFICULTY_LABEL[d] : "All"}
            </button>
          ))}
        </div>
      </div>

      {isLoading ? (
        <div className="flex h-48 items-center justify-center text-muted">
          <Spinner />
        </div>
      ) : questions && questions.length === 0 ? (
        <Card>
          <EmptyState icon={<BookIcon />} title="No questions here" body="Try another difficulty." />
        </Card>
      ) : (
        <div className="space-y-3">
          {questions?.map((question) => (
            <QuestionCard key={question.id} question={question} />
          ))}
        </div>
      )}
    </div>
  );
}

function QuestionCard({ question }: { question: QuestionDto }) {
  const [open, setOpen] = useState(false);
  return (
    <Card className="overflow-hidden">
      <button
        onClick={() => setOpen(!open)}
        className="flex w-full items-center justify-between gap-4 px-5 py-4 text-left transition-colors hover:bg-surface-2/50"
      >
        <div className="flex items-center gap-3">
          <DifficultyBadge difficulty={question.difficulty} />
          <span className="font-medium">{question.title}</span>
        </div>
        <ChevronDownIcon size={18} className={`text-muted transition-transform ${open ? "rotate-180" : ""}`} />
      </button>
      {open && (
        <div className="animate-fade-in space-y-4 border-t border-line p-5">
          <Prompt text={question.prompt} />
          <Block icon={<LightbulbIcon size={15} />} title="Hints" subtitle={`${question.hints.length}`} collapsible>
            <ol className="list-decimal space-y-1.5 pl-5 text-sm text-muted">
              {question.hints.map((hint) => (
                <li key={hint}>{hint}</li>
              ))}
            </ol>
          </Block>
          <Block icon={<ClipboardIcon size={15} />} title="What good looks like" collapsible>
            <ul className="list-disc space-y-1.5 pl-5 text-sm text-muted">
              {question.rubric.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ul>
          </Block>
          <Block icon={<FlagIcon size={15} />} title="Follow-ups" collapsible>
            <ul className="list-disc space-y-1.5 pl-5 text-sm text-muted">
              {question.followUps.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ul>
          </Block>
        </div>
      )}
    </Card>
  );
}
