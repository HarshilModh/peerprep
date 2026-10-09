import { useQuery } from "@tanstack/react-query";
import { api } from "../api/client";
import { queryKeys } from "../lib/queryKeys";
import type { MatchingStatusDto } from "../api/types";

/** Shared by the dashboard and the global match banner (one cache entry, one poller). */
export function useMatchingStatus() {
  return useQuery({
    queryKey: queryKeys.matchingStatus,
    queryFn: () => api<MatchingStatusDto>("/matching/status"),
    // WS events invalidate this instantly; polling is the invariant-5 fallback.
    refetchInterval: (query) => (query.state.data?.state === "WAITING" ? 3000 : 8000),
  });
}
