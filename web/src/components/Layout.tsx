import { useState, type ReactNode } from "react";
import { Link, NavLink, useLocation } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { useMatchingStatus } from "../hooks/useMatchingStatus";
import { Avatar } from "./ui";
import { ArrowRightIcon, BookIcon, HistoryIcon, HomeIcon, LogOutIcon, SettingsIcon, ZapIcon } from "./icons";

const NAV = [
  { to: "/", label: "Practice", icon: HomeIcon, end: true },
  { to: "/library", label: "Library", icon: BookIcon, end: false },
  { to: "/history", label: "History", icon: HistoryIcon, end: false },
];

export function Logo() {
  return (
    <Link to="/" className="flex items-center gap-2.5">
      <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-gradient-to-br from-brand-400 to-brand-700 shadow-lg shadow-brand-900/50">
        <ZapIcon size={16} className="text-white" />
      </span>
      <span className="text-[17px] font-bold tracking-tight">PeerPrep</span>
    </Link>
  );
}

export function Layout({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-30 border-b border-line/70 bg-canvas/75 backdrop-blur-xl">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <div className="flex items-center gap-8">
            <Logo />
            <nav className="hidden items-center gap-1 sm:flex">
              {NAV.map(({ to, label, icon: Icon, end }) => (
                <NavLink
                  key={to}
                  to={to}
                  end={end}
                  className={({ isActive }) =>
                    `flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                      isActive ? "bg-surface-2 text-fg" : "text-muted hover:text-fg"
                    }`
                  }
                >
                  <Icon size={16} />
                  {label}
                </NavLink>
              ))}
            </nav>
          </div>
          <div className="relative">
            <button
              onClick={() => setMenuOpen((open) => !open)}
              className="flex items-center gap-2.5 rounded-xl px-2 py-1.5 transition-colors hover:bg-surface-2"
            >
              <span className="hidden text-sm text-muted sm:inline">{user?.displayName}</span>
              <Avatar name={user?.displayName ?? "?"} size={32} />
            </button>
            {menuOpen && (
              <>
                <div className="fixed inset-0 z-10" onClick={() => setMenuOpen(false)} />
                <div className="absolute right-0 z-20 mt-2 w-56 animate-fade-in rounded-xl border border-line bg-surface-2 p-1.5 shadow-2xl shadow-black/50">
                  <div className="px-3 py-2">
                    <p className="text-sm font-medium">{user?.displayName}</p>
                    <p className="truncate text-xs text-muted">{user?.email}</p>
                  </div>
                  <div className="my-1 h-px bg-line" />
                  <Link
                    to="/settings"
                    onClick={() => setMenuOpen(false)}
                    className="flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-muted hover:bg-surface-3 hover:text-fg"
                  >
                    <SettingsIcon size={15} /> Preferences
                  </Link>
                  <button
                    onClick={() => void logout()}
                    className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm text-muted hover:bg-surface-3 hover:text-fg"
                  >
                    <LogOutIcon size={15} /> Log out
                  </button>
                </div>
              </>
            )}
          </div>
        </div>
        <nav className="flex gap-1 border-t border-line/60 px-4 py-2 sm:hidden">
          {NAV.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                `flex flex-1 items-center justify-center gap-1.5 rounded-lg py-1.5 text-xs font-medium ${
                  isActive ? "bg-surface-2 text-fg" : "text-muted"
                }`
              }
            >
              <Icon size={14} /> {label}
            </NavLink>
          ))}
        </nav>
      </header>
      <MatchBanner />
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">{children}</main>
    </div>
  );
}

/**
 * A live match follows you around the app: if you wander off to History while matched, the
 * 60s accept window is still ticking — this banner makes sure you don't miss it.
 */
function MatchBanner() {
  const { data: status } = useMatchingStatus();
  const location = useLocation();
  if (status?.state !== "MATCHED" || !status.sessionId) return null;
  if (location.pathname === `/session/${status.sessionId}`) return null;
  return (
    <div className="border-b border-emerald-500/20 bg-emerald-500/10">
      <div className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-2.5 sm:px-6">
        <p className="flex items-center gap-2 text-sm text-emerald-200">
          <span className="h-2 w-2 animate-pulse rounded-full bg-emerald-400" />
          You have a live match waiting for you.
        </p>
        <Link
          to={`/session/${status.sessionId}`}
          className="flex items-center gap-1.5 text-sm font-semibold text-emerald-300 hover:text-emerald-200"
        >
          Open session <ArrowRightIcon size={15} />
        </Link>
      </div>
    </div>
  );
}
