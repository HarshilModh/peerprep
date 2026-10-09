# PeerPrep

Peer mock-interview matching platform. Enter a matchmaking queue with preferences (topic,
difficulty, language); a **concurrency-safe pairing engine** matches you with a compatible
peer *exactly once*, spins up a session with a 60-second accept window, and handles the full
lifecycle — accept/decline, server-authoritative no-show timeouts, post-session feedback
exchange, and an AI-synthesized debrief.

**The heart of the project is the pairing engine**: Postgres advisory locks +
`SELECT ... FOR UPDATE SKIP LOCKED` + conditional updates guarantee that no user is ever
matched into two sessions, even with many concurrent joins across multiple API instances.
A dedicated integration test fires 20 simultaneous joins against a real Postgres
(Testcontainers) and asserts exactly-once pairing at the database level.

## Stack

| Layer     | Tech |
|-----------|------|
| Backend   | Java 21, Spring Boot 3.5 (Web, Data JPA, Security, WebSocket, Validation, Actuator) |
| Database  | PostgreSQL 16, Flyway migrations, Hibernate |
| Coordination | Redis 7 (presence TTLs), ShedLock (multi-instance job locking), Postgres advisory locks |
| Realtime  | STOMP over WebSocket (match-found + session lifecycle events, after-commit fanout) |
| Auth      | JWT access tokens (15 min) + rotating opaque refresh tokens with reuse detection (httpOnly cookie) |
| AI        | Spring AI + OpenAI — async post-session feedback synthesis with bounded retries |
| Frontend  | React 18, Vite, TypeScript, Tailwind, TanStack Query, STOMP.js |
| Testing   | JUnit 5, Mockito, Testcontainers (Postgres + Redis), concurrency tests |
| Infra     | Docker Compose, GitHub Actions CI |

## Architecture highlights

- **Exactly-once pairing** — enforced by the database, not application code: a partial unique
  index allows one `WAITING` queue entry per user; candidate selection locks rows with
  `FOR UPDATE SKIP LOCKED`; status transitions are conditional updates where 0 affected rows
  means "lost the race", never an error. A per-topic `pg_advisory_xact_lock` serializes
  match attempts that could pair with each other across instances, making liveness deterministic.
- **Search widening** — the longer you wait, the wider the match: exact → ±1 difficulty (30s) →
  any level (2m). A ShedLock sweep retries widened waiters and expires entries of users who
  closed the tab, so nobody is ever matched with a ghost.
- **Interview room** — each session is two rounds with swapped roles. Questions come from a
  seeded bank at each candidate's own difficulty; the interviewer sees hints, a rubric and
  follow-ups, the candidate only the prompt. The candidate's shared pad is single-writer with
  optimistic versioning, mirrored live to the interviewer.
- **Append-only queue** — entries never return to `WAITING`; a requeue (after a declined or
  expired match) is a fresh row carrying the original `joined_at` so nobody loses their place.
- **Server-authoritative timeouts** — accept windows and no-show detection run via
  `@Scheduled` + ShedLock so exactly one instance fires; clients never decide expiry.
- **WS events are hints, REST is truth** — every WebSocket event has a REST equivalent the
  client refetches; a lost frame costs latency, never correctness.
- **Refresh-token rotation with reuse detection** — presenting an already-consumed token
  revokes the user's whole token family (and the revocation survives the 401 via
  `noRollbackFor`).
- **AI kept out of the critical path** — feedback synthesis runs in a background job with
  3 bounded retries; the human feedback flow never blocks on the LLM.

## Run it

```bash
# Full stack (frontend on :3000, API on :8080)
docker compose up --build

# Local development
docker compose up -d postgres redis
cd api && ./mvnw spring-boot:run
cd web && npm install && npm run dev      # http://localhost:5173

# Tests (unit + Testcontainers integration; needs Docker)
cd api && ./mvnw verify
```

Configuration via env vars (see `.env.example`): `DB_URL`, `DB_USER`, `DB_PASS`, `REDIS_URL`,
`JWT_SECRET`, `OPENAI_API_KEY` (optional — without it the AI debrief simply parks as
`SYNTHESIS_FAILED` after retries; everything else works).

## Demo script (two browsers)

1. Open http://localhost:3000 in two browser profiles; register a user in each.
2. In both: pick a topic and level, then **Find a partner** (try different levels — after 30s
   the search widens and they still pair).
3. Both browsers jump to the accept screen; accept within 60s (decline instead, and the
   partner is automatically requeued without losing queue priority).
4. In the room, the interviewer sees the question script; the candidate writes on the shared
   pad, mirrored live. **Swap roles** for round 2, then **Finish & give feedback**.
5. Each side's feedback unlocks only after both submit, then the AI debrief appears.
6. Check History for stats, and Library to study the question bank solo.

## Repo layout

```
api/   Spring Boot service (modules: auth, user, matching ⭐, session, interview, realtime, feedback, ai)
web/   React + Vite frontend
docs/  JAVA_NOTES.md (modern-Java review sheet), PHASE2_MATCHING_WALKTHROUGH.md (engine design)
```
