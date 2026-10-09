package com.peerprep.realtime;

/**
 * The wire payload for /user/queue/events. Invariant 5: these are best-effort notifications — every
 * one of them has a REST equivalent (GET /matching/status, GET /sessions/{id}) that the client
 * refetches on receipt; a lost frame loses nothing but latency.
 */
public record RealtimeEvent(String type, String sessionId) {}
