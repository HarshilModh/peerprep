import { useEffect, useRef, useState, type KeyboardEvent, type ReactNode } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "../../api/client";
import { queryKeys } from "../../lib/queryKeys";
import { useNow } from "../../hooks/useNow";
import type { PadDto, ProgrammingLanguage, Topic } from "../../api/types";
import { LANGUAGE_LABEL } from "../../lib/format";
import { Spinner } from "../ui";

const PLACEHOLDER: Record<Topic, (language: ProgrammingLanguage) => string> = {
  ALGORITHMS: (l) => `// Think out loud, then write your ${LANGUAGE_LABEL[l]} solution here…`,
  FRONTEND: (l) => `// Sketch your component / ${LANGUAGE_LABEL[l]} code here…`,
  SQL: () => "-- Write your query here…",
  SYSTEM_DESIGN: () =>
    "Requirements →\n\nCapacity estimates →\n\nAPI →\n\nData model →\n\nHigh-level components →\n\nBottlenecks & trade-offs →",
  BEHAVIORAL: () => "Situation →\n\nTask →\n\nAction →\n\nResult →\n\nWhat I learned →",
};

function padPath(sessionId: string, round: number) {
  return `/sessions/${sessionId}/pads/${round}`;
}

/**
 * The round's shared pad. Single-writer by design (backend PadService): the candidate edits,
 * the interviewer watches a live, read-only mirror.
 */
export function Pad({
  sessionId,
  round,
  topic,
  language,
  live,
}: {
  sessionId: string;
  round: number;
  topic: Topic;
  language: ProgrammingLanguage;
  /** false = review mode after the session: plain read-only, no polling */
  live: boolean;
}) {
  const { data: pad } = useQuery({
    queryKey: queryKeys.pad(sessionId, round),
    queryFn: () => api<PadDto>(padPath(sessionId, round)),
    // WS PAD_UPDATED invalidates instantly for the watcher; polling is the fallback.
    refetchInterval: (query) => (live && query.state.data && !query.state.data.editable ? 2500 : false),
  });

  if (!pad) {
    return (
      <div className="flex h-full min-h-72 items-center justify-center text-muted">
        <Spinner />
      </div>
    );
  }
  if (live && pad.editable) {
    // Keyed by round: the editor's draft state belongs to exactly one round's pad.
    return (
      <CandidateEditor
        key={round}
        sessionId={sessionId}
        initial={pad}
        placeholder={PLACEHOLDER[topic](language)}
      />
    );
  }
  return <ReadOnlyPad pad={pad} live={live} emptyText={live ? "Your partner hasn't written anything yet." : "Nothing was written on the pad this round."} />;
}

type SaveState = "saved" | "dirty" | "saving" | "reloaded" | "locked" | "error";

function CandidateEditor({
  sessionId,
  initial,
  placeholder,
}: {
  sessionId: string;
  initial: PadDto;
  placeholder: string;
}) {
  const queryClient = useQueryClient();
  // The draft is local on purpose: it's what the candidate is typing *right now*, ahead of the
  // server. Server state (PadDto) seeds it once and wins again only on a version conflict.
  const [text, setText] = useState(initial.content);
  const [saveState, setSaveState] = useState<SaveState>("saved");
  const baseVersion = useRef(initial.version);
  const latest = useRef(initial.content);
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const inFlight = useRef(false);
  const queued = useRef(false);
  const gutter = useRef<HTMLDivElement>(null);

  async function save() {
    if (inFlight.current) {
      queued.current = true; // one save at a time, so baseVersion is always current
      return;
    }
    inFlight.current = true;
    setSaveState("saving");
    const content = latest.current;
    try {
      const saved = await api<PadDto>(padPath(sessionId, initial.round), {
        method: "PUT",
        body: JSON.stringify({ content, baseVersion: baseVersion.current }),
      });
      baseVersion.current = saved.version;
      setSaveState(latest.current === content ? "saved" : "dirty");
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) {
        // Another tab of ours saved first: adopt the server copy rather than clobber it.
        const server = await api<PadDto>(padPath(sessionId, initial.round));
        baseVersion.current = server.version;
        latest.current = server.content;
        setText(server.content);
        setSaveState("reloaded");
      } else if (e instanceof ApiError && e.status === 403) {
        setSaveState("locked"); // round moved on; the session refetch will swap views
        queryClient.invalidateQueries({ queryKey: queryKeys.session(sessionId) });
      } else {
        setSaveState("error");
      }
    } finally {
      inFlight.current = false;
      if (queued.current) {
        queued.current = false;
        void save();
      }
    }
  }

  function onChange(value: string) {
    setText(value);
    latest.current = value;
    setSaveState("dirty");
    clearTimeout(timer.current);
    timer.current = setTimeout(() => {
      timer.current = undefined; // fired: nothing left for the unmount flush to do
      void save();
    }, 600);
  }

  // Flush a pending debounce if the editor goes away (e.g. roles swapped mid-keystroke).
  useEffect(
    () => () => {
      if (timer.current) {
        clearTimeout(timer.current);
        void save();
      }
    },
    [], // mount/unmount only: save() reads everything it needs from refs

  );

  function onKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key !== "Tab") return;
    event.preventDefault();
    const el = event.currentTarget;
    const { selectionStart, selectionEnd } = el;
    const next = text.slice(0, selectionStart) + "  " + text.slice(selectionEnd);
    onChange(next);
    requestAnimationFrame(() => el.setSelectionRange(selectionStart + 2, selectionStart + 2));
  }

  const lines = Math.max(1, text.split("\n").length);
  return (
    <div className="flex h-full flex-col">
      <PadToolbar>
        <SaveIndicator state={saveState} />
      </PadToolbar>
      <div className="relative flex min-h-72 flex-1 overflow-hidden font-mono text-[13px] leading-6">
        <div
          ref={gutter}
          className="w-11 shrink-0 overflow-hidden border-r border-line bg-surface-2/40 py-3 pr-2 text-right text-subtle select-none"
        >
          {Array.from({ length: lines }, (_, i) => (
            <div key={i}>{i + 1}</div>
          ))}
        </div>
        <textarea
          value={text}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={onKeyDown}
          onScroll={(e) => {
            if (gutter.current) gutter.current.scrollTop = e.currentTarget.scrollTop;
          }}
          placeholder={placeholder}
          spellCheck={false}
          autoFocus
          className="flex-1 resize-none bg-transparent px-4 py-3 text-fg outline-none placeholder:text-subtle"
          aria-label="Shared pad"
        />
      </div>
    </div>
  );
}

function ReadOnlyPad({ pad, live, emptyText }: { pad: PadDto; live: boolean; emptyText: string }) {
  const now = useNow(1000);
  const ago = pad.updatedAt ? Math.max(0, Math.round((now - new Date(pad.updatedAt).getTime()) / 1000)) : null;
  const lines = pad.content ? pad.content.split("\n") : [];
  return (
    <div className="flex h-full flex-col">
      {live && (
        <PadToolbar>
          <span className="flex items-center gap-1.5 text-xs text-muted">
            <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-emerald-400" />
            Watching live{ago !== null && ` · updated ${ago < 5 ? "just now" : `${ago}s ago`}`}
          </span>
        </PadToolbar>
      )}
      {lines.length === 0 ? (
        <div className="flex min-h-48 flex-1 items-center justify-center px-6 text-center text-sm text-subtle">
          {emptyText}
        </div>
      ) : (
        <div className="min-h-48 flex-1 overflow-auto py-3 font-mono text-[13px] leading-6">
          {lines.map((line, i) => (
            <div key={i} className="flex">
              <span className="w-11 shrink-0 pr-2 text-right text-subtle select-none">{i + 1}</span>
              <span className="px-4 whitespace-pre-wrap text-fg/90">{line || " "}</span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function PadToolbar({ children }: { children: ReactNode }) {
  return (
    <div className="flex h-10 shrink-0 items-center justify-between border-b border-line px-4">
      <div className="flex gap-1.5">
        <span className="h-2.5 w-2.5 rounded-full bg-rose-400/60" />
        <span className="h-2.5 w-2.5 rounded-full bg-amber-400/60" />
        <span className="h-2.5 w-2.5 rounded-full bg-emerald-400/60" />
      </div>
      {children}
    </div>
  );
}

const SAVE_LABEL: Record<SaveState, { text: string; tone: string }> = {
  saved: { text: "Saved · partner sees this live", tone: "text-muted" },
  dirty: { text: "Typing…", tone: "text-muted" },
  saving: { text: "Saving…", tone: "text-muted" },
  reloaded: { text: "Reloaded newer copy from another tab", tone: "text-amber-300" },
  locked: { text: "Round ended — pad is read-only", tone: "text-amber-300" },
  error: { text: "Couldn't save — retrying on next edit", tone: "text-rose-300" },
};

function SaveIndicator({ state }: { state: SaveState }) {
  const { text, tone } = SAVE_LABEL[state];
  return <span className={`text-xs ${tone}`}>{text}</span>;
}
