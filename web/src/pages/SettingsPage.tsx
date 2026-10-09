import { useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "../api/client";
import { queryKeys } from "../lib/queryKeys";
import { DIFFICULTIES, LANGUAGES, TOPICS, type PreferencesDto } from "../api/types";
import { DIFFICULTY_LABEL, LANGUAGE_LABEL, TOPIC_LABEL } from "../lib/format";
import { Button, Card, ErrorText, Spinner } from "../components/ui";
import { CheckIcon } from "../components/icons";

export function SettingsPage() {
  const { data: preferences, isLoading } = useQuery({
    queryKey: queryKeys.preferences,
    queryFn: () =>
      api<PreferencesDto>("/users/me/preferences").catch((e) => {
        if (e instanceof ApiError && e.status === 404) return null;
        throw e;
      }),
  });

  return (
    <div className="mx-auto max-w-2xl animate-fade-in space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Preferences</h1>
        <p className="mt-1 text-sm text-muted">
          Defaults for the matchmaking picker. You can always change them right before you join.
        </p>
      </div>
      {isLoading ? (
        <div className="flex h-48 items-center justify-center text-muted">
          <Spinner />
        </div>
      ) : (
        <PreferencesForm current={preferences ?? null} />
      )}
    </div>
  );
}

function PreferencesForm({ current }: { current: PreferencesDto | null }) {
  const queryClient = useQueryClient();
  // Form draft (client state) seeded from the server once; saving invalidates the query.
  const [form, setForm] = useState<PreferencesDto>(
    current ?? {
      topic: "ALGORITHMS",
      difficulty: "MEDIUM",
      language: "JAVA",
      timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
      windowStart: "18:00",
      windowEnd: "22:00",
    },
  );

  const save = useMutation({
    mutationFn: (preferences: PreferencesDto) =>
      api<PreferencesDto>("/users/me/preferences", { method: "PUT", body: JSON.stringify(preferences) }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.preferences }),
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    save.mutate(form);
  }

  return (
    <Card className="p-6">
      <form onSubmit={onSubmit} className="space-y-6">
        <div className="grid gap-5 sm:grid-cols-3">
          <div>
            <label className="label" htmlFor="topic">Default topic</label>
            <select
              id="topic"
              className="field"
              value={form.topic}
              onChange={(e) => setForm({ ...form, topic: e.target.value as PreferencesDto["topic"] })}
            >
              {TOPICS.map((topic) => (
                <option key={topic} value={topic}>{TOPIC_LABEL[topic]}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="label" htmlFor="difficulty">Difficulty</label>
            <select
              id="difficulty"
              className="field"
              value={form.difficulty}
              onChange={(e) => setForm({ ...form, difficulty: e.target.value as PreferencesDto["difficulty"] })}
            >
              {DIFFICULTIES.map((difficulty) => (
                <option key={difficulty} value={difficulty}>{DIFFICULTY_LABEL[difficulty]}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="label" htmlFor="language">Language</label>
            <select
              id="language"
              className="field"
              value={form.language}
              onChange={(e) => setForm({ ...form, language: e.target.value as PreferencesDto["language"] })}
            >
              {LANGUAGES.map((language) => (
                <option key={language} value={language}>{LANGUAGE_LABEL[language]}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="h-px bg-line" />

        <div>
          <p className="text-sm font-medium">Availability</p>
          <p className="mt-0.5 text-xs text-muted">When you usually practise, in your own timezone.</p>
          <div className="mt-4 grid gap-5 sm:grid-cols-3">
            <div>
              <label className="label" htmlFor="timezone">Timezone</label>
              <input
                id="timezone"
                className="field"
                value={form.timezone}
                onChange={(e) => setForm({ ...form, timezone: e.target.value })}
              />
            </div>
            <div>
              <label className="label" htmlFor="from">From</label>
              <input
                id="from"
                type="time"
                className="field"
                value={form.windowStart}
                onChange={(e) => setForm({ ...form, windowStart: e.target.value })}
              />
            </div>
            <div>
              <label className="label" htmlFor="until">Until</label>
              <input
                id="until"
                type="time"
                className="field"
                value={form.windowEnd}
                onChange={(e) => setForm({ ...form, windowEnd: e.target.value })}
              />
            </div>
          </div>
        </div>

        <ErrorText error={save.error} />
        <div className="flex justify-end">
          <Button type="submit" variant="primary" loading={save.isPending}>
            {save.isSuccess ? (
              <>
                <CheckIcon size={16} /> Saved
              </>
            ) : (
              "Save preferences"
            )}
          </Button>
        </div>
      </form>
    </Card>
  );
}
