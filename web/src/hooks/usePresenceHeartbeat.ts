import { useEffect } from "react";
import { api } from "../api/client";

/**
 * App-wide presence: while any tab is open the server sees you as online (30s Redis TTL).
 * The queue sweep expires WAITING entries of users who stop heartbeating, so closing the tab
 * takes you out of matchmaking instead of leaving a ghost for someone to be matched with.
 */
export function usePresenceHeartbeat(enabled: boolean) {
  useEffect(() => {
    if (!enabled) return;
    const beat = () => void api<void>("/presence/heartbeat", { method: "POST" }).catch(() => {});
    beat();
    const interval = setInterval(beat, 10_000);
    return () => clearInterval(interval);
  }, [enabled]);
}
