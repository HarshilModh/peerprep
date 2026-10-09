import { useState, type FormEvent } from "react";
import { useAuth } from "../auth/AuthContext";
import { Logo } from "../components/Layout";
import { Button, ErrorText } from "../components/ui";
import { ClipboardIcon, SwapIcon, UsersIcon } from "../components/icons";

const FEATURES = [
  {
    icon: UsersIcon,
    title: "Matched in seconds",
    body: "Pick a topic and level — the queue pairs you with a compatible peer, widening the search the longer you wait.",
  },
  {
    icon: SwapIcon,
    title: "Both sides of the table",
    body: "Interview your partner, then swap. You get a curated question, hints and a rubric when it's your turn to ask.",
  },
  {
    icon: ClipboardIcon,
    title: "Feedback that sticks",
    body: "Structured peer feedback after every session, plus an AI debrief with concrete action items.",
  },
];

export function AuthPage() {
  const { login, register } = useAuth();
  const [mode, setMode] = useState<"login" | "register">("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setBusy(true);
    try {
      if (mode === "login") await login(email, password);
      else await register(email, password, displayName);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <section className="relative hidden overflow-hidden border-r border-line bg-surface/40 p-12 lg:flex lg:flex-col lg:justify-between">
        <div className="pointer-events-none absolute -top-40 -left-40 h-[36rem] w-[36rem] rounded-full bg-brand-600/20 blur-3xl" />
        <Logo />
        <div className="relative max-w-md">
          <h1 className="text-4xl leading-tight font-bold tracking-tight">
            Practice interviews
            <br />
            <span className="bg-gradient-to-r from-brand-300 to-sky-300 bg-clip-text text-transparent">
              with real engineers.
            </span>
          </h1>
          <p className="mt-4 text-muted">
            Live peer mock interviews for algorithms, system design, SQL, frontend and behavioral
            rounds — free, fast, and on your schedule.
          </p>
          <ul className="mt-10 space-y-6">
            {FEATURES.map(({ icon: Icon, title, body }) => (
              <li key={title} className="flex gap-4">
                <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-surface-3 text-brand-300 ring-1 ring-line">
                  <Icon size={18} />
                </span>
                <div>
                  <p className="font-medium">{title}</p>
                  <p className="mt-0.5 text-sm text-muted">{body}</p>
                </div>
              </li>
            ))}
          </ul>
        </div>
        <p className="relative text-xs text-subtle">Exactly-once matching · Server-authoritative timers</p>
      </section>

      <section className="flex items-center justify-center p-6">
        <form onSubmit={onSubmit} className="w-full max-w-sm animate-fade-in space-y-5">
          <div className="lg:hidden">
            <Logo />
          </div>
          <div>
            <h2 className="text-2xl font-bold tracking-tight">
              {mode === "login" ? "Welcome back" : "Create your account"}
            </h2>
            <p className="mt-1 text-sm text-muted">
              {mode === "login"
                ? "Log in to jump back into the queue."
                : "Your first mock interview is a minute away."}
            </p>
          </div>

          {mode === "register" && (
            <div>
              <label className="label" htmlFor="displayName">
                Display name
              </label>
              <input
                id="displayName"
                className="field"
                placeholder="Ada Lovelace"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                required
              />
            </div>
          )}
          <div>
            <label className="label" htmlFor="email">
              Email
            </label>
            <input
              id="email"
              className="field"
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>
          <div>
            <label className="label" htmlFor="password">
              Password
            </label>
            <input
              id="password"
              className="field"
              type="password"
              autoComplete={mode === "login" ? "current-password" : "new-password"}
              placeholder="8+ characters"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              minLength={8}
            />
          </div>

          <ErrorText error={error} />

          <Button type="submit" variant="primary" size="lg" loading={busy} className="w-full">
            {mode === "login" ? "Log in" : "Create account"}
          </Button>
          <p className="text-center text-sm text-muted">
            {mode === "login" ? "New to PeerPrep?" : "Already have an account?"}{" "}
            <button
              type="button"
              onClick={() => {
                setMode(mode === "login" ? "register" : "login");
                setError(null);
              }}
              className="font-medium text-brand-300 hover:text-brand-200"
            >
              {mode === "login" ? "Create an account" : "Log in"}
            </button>
          </p>
        </form>
      </section>
    </div>
  );
}
