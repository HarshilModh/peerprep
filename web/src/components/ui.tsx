import type { ButtonHTMLAttributes, ReactNode } from "react";
import type { Difficulty, SessionStatus } from "../api/types";
import { DIFFICULTY_LABEL, STATUS_LABEL, initials } from "../lib/format";

type Variant = "primary" | "secondary" | "ghost" | "danger" | "success";

const VARIANT: Record<Variant, string> = {
  primary:
    "bg-gradient-to-b from-brand-400 to-brand-600 text-white shadow-lg shadow-brand-900/40 hover:from-brand-300 hover:to-brand-500",
  secondary: "border border-line bg-surface-2 text-fg hover:border-line-strong hover:bg-surface-3",
  ghost: "text-muted hover:bg-surface-2 hover:text-fg",
  danger: "border border-rose-500/30 bg-rose-500/10 text-rose-300 hover:bg-rose-500/20",
  success:
    "bg-gradient-to-b from-emerald-400 to-emerald-600 text-emerald-950 shadow-lg shadow-emerald-900/40 hover:from-emerald-300 hover:to-emerald-500",
};

export function Button({
  variant = "secondary",
  size = "md",
  loading = false,
  className = "",
  children,
  disabled,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: Variant;
  size?: "sm" | "md" | "lg";
  loading?: boolean;
}) {
  const sizes = { sm: "h-8 px-3 text-xs", md: "h-10 px-4 text-sm", lg: "h-12 px-6 text-base" };
  return (
    <button
      className={`inline-flex items-center justify-center gap-2 rounded-xl font-medium whitespace-nowrap transition-all duration-150 active:scale-[0.98] disabled:pointer-events-none disabled:opacity-50 ${sizes[size]} ${VARIANT[variant]} ${className}`}
      disabled={disabled || loading}
      {...props}
    >
      {loading && <Spinner size={14} />}
      {children}
    </button>
  );
}

export function Card({
  children,
  className = "",
  glow = false,
}: {
  children?: ReactNode;
  className?: string;
  glow?: boolean;
}) {
  return (
    <div
      className={`rounded-2xl border border-line bg-surface/80 backdrop-blur-sm ${glow ? "shadow-[0_0_0_1px_rgba(124,92,255,0.15),0_20px_60px_-20px_rgba(124,92,255,0.35)]" : "shadow-xl shadow-black/20"} ${className}`}
    >
      {children}
    </div>
  );
}

export function SectionTitle({
  icon,
  title,
  action,
}: {
  icon?: ReactNode;
  title: string;
  action?: ReactNode;
}) {
  return (
    <div className="mb-4 flex items-center justify-between gap-3">
      <h2 className="flex items-center gap-2 text-sm font-semibold tracking-wide text-muted uppercase">
        {icon}
        {title}
      </h2>
      {action}
    </div>
  );
}

export function Spinner({ size = 18 }: { size?: number }) {
  return (
    <span
      className="inline-block animate-spin rounded-full border-2 border-current border-t-transparent opacity-70"
      style={{ width: size, height: size }}
      aria-label="Loading"
    />
  );
}

const DIFFICULTY_STYLE: Record<Difficulty, string> = {
  EASY: "bg-emerald-500/10 text-emerald-300 ring-emerald-500/25",
  MEDIUM: "bg-amber-500/10 text-amber-300 ring-amber-500/25",
  HARD: "bg-rose-500/10 text-rose-300 ring-rose-500/25",
};

export function DifficultyBadge({ difficulty }: { difficulty: Difficulty }) {
  return (
    <span
      className={`inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${DIFFICULTY_STYLE[difficulty]}`}
    >
      {DIFFICULTY_LABEL[difficulty]}
    </span>
  );
}

const STATUS_STYLE: Record<SessionStatus, string> = {
  PENDING_ACCEPT: "bg-amber-500/10 text-amber-300 ring-amber-500/25",
  ACTIVE: "bg-emerald-500/10 text-emerald-300 ring-emerald-500/25",
  COMPLETED: "bg-brand-500/10 text-brand-200 ring-brand-500/25",
  CANCELLED: "bg-zinc-500/10 text-zinc-400 ring-zinc-500/25",
  NO_SHOW: "bg-rose-500/10 text-rose-300 ring-rose-500/25",
};

export function StatusBadge({ status }: { status: SessionStatus }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${STATUS_STYLE[status]}`}
    >
      {status === "ACTIVE" && <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-current" />}
      {STATUS_LABEL[status]}
    </span>
  );
}

export function Tag({ children }: { children: ReactNode }) {
  return (
    <span className="inline-flex items-center gap-1 rounded-md bg-surface-3 px-2 py-0.5 text-xs text-muted ring-1 ring-line ring-inset">
      {children}
    </span>
  );
}

const AVATAR_HUES = [
  "from-violet-500 to-indigo-500",
  "from-sky-500 to-cyan-400",
  "from-emerald-500 to-teal-400",
  "from-amber-500 to-orange-400",
  "from-pink-500 to-rose-400",
];

export function Avatar({
  name,
  size = 36,
  online,
}: {
  name: string;
  size?: number;
  online?: boolean;
}) {
  const hue = AVATAR_HUES[[...name].reduce((sum, ch) => sum + ch.charCodeAt(0), 0) % AVATAR_HUES.length];
  return (
    <span className="relative inline-flex shrink-0">
      <span
        className={`inline-flex items-center justify-center rounded-full bg-gradient-to-br font-semibold text-white ${hue}`}
        style={{ width: size, height: size, fontSize: size * 0.38 }}
      >
        {initials(name) || "?"}
      </span>
      {online !== undefined && (
        <span
          className={`absolute right-0 bottom-0 block rounded-full ring-2 ring-surface ${online ? "bg-emerald-400" : "bg-zinc-500"}`}
          style={{ width: size * 0.3, height: size * 0.3 }}
          title={online ? "Online" : "Offline"}
        />
      )}
    </span>
  );
}

export function EmptyState({
  icon,
  title,
  body,
  action,
}: {
  icon: ReactNode;
  title: string;
  body: string;
  action?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center px-6 py-12 text-center">
      <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-surface-3 text-muted ring-1 ring-line">
        {icon}
      </div>
      <p className="font-medium text-fg">{title}</p>
      <p className="mt-1 max-w-sm text-sm text-muted">{body}</p>
      {action && <div className="mt-5">{action}</div>}
    </div>
  );
}

export function ErrorText({ error }: { error: unknown }) {
  if (!error) return null;
  return (
    <p className="rounded-lg border border-rose-500/20 bg-rose-500/10 px-3 py-2 text-sm text-rose-300">
      {error instanceof Error ? error.message : "Something went wrong"}
    </p>
  );
}

/** Circular countdown: fraction 1 = full ring. */
export function CountdownRing({
  fraction,
  size = 120,
  children,
  tone = "brand",
}: {
  fraction: number;
  size?: number;
  children: ReactNode;
  tone?: "brand" | "danger";
}) {
  const stroke = 6;
  const radius = (size - stroke) / 2;
  const circumference = 2 * Math.PI * radius;
  const clamped = Math.max(0, Math.min(1, fraction));
  return (
    <div className="relative inline-flex items-center justify-center" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={radius} stroke="currentColor" strokeWidth={stroke} fill="none" className="text-surface-3" />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          stroke="currentColor"
          strokeWidth={stroke}
          fill="none"
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={circumference * (1 - clamped)}
          className={`transition-[stroke-dashoffset] duration-1000 ease-linear ${tone === "danger" ? "text-rose-400" : "text-brand-400"}`}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">{children}</div>
    </div>
  );
}
