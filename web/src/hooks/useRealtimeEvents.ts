import { useEffect } from "react";
import { Client } from "@stomp/stompjs";
import { useQueryClient } from "@tanstack/react-query";
import { getAccessToken } from "../api/client";
import { queryKeys } from "../lib/queryKeys";
import type { RealtimeEvent } from "../api/types";

/**
 * Single STOMP connection for the app. Events are best-effort signals (backend invariant 5):
 * on every event we invalidate the relevant queries and refetch over REST — the cache is
 * never patched from the WS payload, so a lost frame costs latency, not correctness.
 */
export function useRealtimeEvents(enabled: boolean) {
  const queryClient = useQueryClient();

  useEffect(() => {
    const token = getAccessToken();
    if (!enabled || !token) return;

    const protocol = window.location.protocol === "https:" ? "wss" : "ws";
    const client = new Client({
      brokerURL: `${protocol}://${window.location.host}/ws`,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 3000,
      onConnect: () => {
        client.subscribe("/user/queue/events", (message) => {
          const event = JSON.parse(message.body) as RealtimeEvent;
          if (event.type === "PAD_UPDATED") {
            // Hot path (fires as the candidate types): refetch only the pads, not the session.
            queryClient.invalidateQueries({ queryKey: [...queryKeys.session(event.sessionId), "pads"] });
            return;
          }
          queryClient.invalidateQueries({ queryKey: queryKeys.matchingStatus });
          queryClient.invalidateQueries({ queryKey: queryKeys.session(event.sessionId) });
          queryClient.invalidateQueries({ queryKey: queryKeys.sessions, exact: true });
          queryClient.invalidateQueries({ queryKey: queryKeys.queueStats });
        });
      },
    });
    client.activate();
    return () => {
      void client.deactivate();
    };
  }, [enabled, queryClient]);
}
