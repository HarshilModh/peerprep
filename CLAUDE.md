# CLAUDE.md — PeerPrep

Peer mock-interview matching platform. Users enter a matchmaking queue with preferences
(topic, difficulty, language, timezone window); the engine pairs them **exactly once** under
concurrency, spins up a live session room (WebSocket), and handles lifecycle (accept window,
no-show timeout, feedback exchange).

**The whole point of this project is the concurrency-safe pairing engine.** When in doubt,
prioritize correctness of matching over features or UI polish.

## Tech Stack

- **Backend:** Java 21, Spring Boot 3.x (web, data-jpa, security, websocket, validation, actuator)
- **DB:** PostgreSQL 16 (Flyway migrations), Spring Data JPA / Hibernate
- **Cache / coordination:** Redis 7 (presence heartbeats, session signaling pub/sub)
- **Real-time:** WebSocket via STOMP (`spring-boot-starter-websocket`), SockJS fallback off
- **Auth:** Spring Security + JWT (access 15m / refresh 7d, refresh rotation)
- **Testing:** JUnit 5, Mockito, **Testcontainers** (Postgres + Redis) for integration tests
- **AI (final phase, minimal):** Spring AI + OpenAI — async post-session feedback synthesis only
- **Frontend:** React 18 + Vite + TypeScript, Tailwind, TanStack Query, STOMP.js client
- **Infra:** Docker Compose (api, postgres, redis, web), GitHub Actions CI

## Repo Layout

```
peerprep/
├── api/                          # Spring Boot service
│   ├── src/main/java/com/peerprep/
│   │   ├── auth/                 # JWT, security config, refresh tokens
│   │   ├── user/                 # profiles, preferences, stats
│   │   ├── matching/             # ⭐ queue entries, pairing engine, locks
│   │   ├── session/              # interview sessions, lifecycle state machine
│   │   ├── realtime/             # STOMP config, WS auth interceptor, event publishers
│   │   ├── feedback/             # post-session ratings/feedback
│   │   ├── ai/                   # final phase: Spring AI feedback synthesis (keep small)
│   │   ├── common/               # exceptions, error model, config, clock
│   │   └── PeerPrepApplication.java
│   └── src/main/resources/db/migration/   # Flyway V__*.sql — never edit applied migrations
├── web/                          # React + Vite frontend
└── docker-compose.yml
```

## Commands

```bash
# Backend (run from api/)
./mvnw spring-boot:run                        # needs postgres+redis up (docker compose up -d postgres redis)
./mvnw test                                   # unit tests only
./mvnw verify                                 # unit + Testcontainers integration tests (needs Docker)
./mvnw spotless:apply                         # format — run before every commit
./mvnw flyway:info -Dflyway.configFiles=...   # check migration state

# Frontend (run from web/)
npm run dev
npm run build && npm run lint && npm run typecheck

# Full stack
docker compose up --build
```

CI runs `./mvnw verify` and `npm run build && npm run lint`. Don't claim a task is done
until `./mvnw verify` passes locally.

## Pairing Engine — Invariants (do not violate)

These are the core guarantees. Any change touching `matching/` or `session/` must preserve them:

1. **Exactly-once pairing.** A queue entry is matched into at most one session, ever.
   Enforced at the DB level, not just in application code:
   - Candidate selection uses `SELECT ... FOR UPDATE SKIP LOCKED` on `queue_entries`
     (native query) inside a single `@Transactional` method — never two transactions.
   - `queue_entries.status` transitions `WAITING → MATCHED` are guarded by a
     `WHERE status = 'WAITING'` conditional update; treat 0 rows updated as a lost race, not an error.
   - Partial unique index guarantees one active entry per user:
     `CREATE UNIQUE INDEX ON queue_entries(user_id) WHERE status = 'WAITING'`.
2. **No self-matching and no rematch with the same partner within 24h** (checked inside the
   locking transaction, not before it).
3. **Session state machine is one-directional:**
   `PENDING_ACCEPT → ACTIVE → COMPLETED` or `→ CANCELLED/NO_SHOW`. Transitions go through
   `SessionService.transition(...)` only — never set the status field directly. Optimistic
   locking via `@Version` on `sessions`.
4. **Timeouts are server-authoritative.** Accept window (60s) and no-show detection run via
   `@Scheduled` jobs with `SHEDLOCK` (shedlock-spring) so multiple API instances don't
   double-fire. Clients never decide expiry.
5. **WebSocket events are best-effort notifications, never the source of truth.** Every WS
   event has a REST equivalent the client can poll/refetch (TanStack Query invalidation).
   If the matcher pairs two users and the WS message is lost, the client must still discover
   the match via `GET /api/v1/matching/status`.
6. **Queue entries are append-only; requeue means a new row.** A `queue_entries` row never
   returns to `WAITING` once it leaves it (terminal statuses: `MATCHED`, `CANCELLED`,
   `EXPIRED`). When a `PENDING_ACCEPT` session dies (decline or 60s accept-window expiry),
   the **non-offending** user is auto-requeued with a *fresh* entry that carries over the
   original `joined_at` for queue priority; the decliner / no-show is **not** auto-requeued.
   This keeps the partial unique index sound and the queue history auditable.

**Matching strategy (decided):** match-on-join — joining the queue runs the locked candidate
selection (invariant 1) against compatible `WAITING` entries in that same transaction; if no
candidate, the entry just waits. There is no matcher sweep in Phase 2. A `@Scheduled`
preference-relaxation sweep (widen acceptable difficulty as wait time grows, reusing the same
locked selection query) is now built: `QueueMaintenanceJob` + `SearchTier`. The advisory lock is
per **topic** because compatibility crosses difficulty/language within a topic.

If asked to "simplify" or "optimize" the matcher, do not replace the DB locking with
in-memory structures (maps, synchronized blocks) — the design assumes multiple API instances.

## Conventions

### Java / Spring
- Constructor injection only (no `@Autowired` on fields). Prefer `final` fields + Lombok
  `@RequiredArgsConstructor`. Lombok allowed: `@Getter @Builder @RequiredArgsConstructor`;
  avoid `@Data` on entities.
- Controllers are thin: validate (`@Valid` + jakarta validation), delegate to services,
  return DTOs. **Never return JPA entities from controllers.** DTOs are Java `record`s in
  a `dto/` subpackage per module; map manually (no MapStruct for now).
- `@Transactional` lives on service methods, not controllers or repositories.
  Read-only paths use `@Transactional(readOnly = true)`.
- Time: inject `Clock` (defined in `common/config`) — never call `Instant.now()` directly,
  it breaks timeout tests. All timestamps are `Instant`, stored as `timestamptz`.
- Errors: throw subclasses of `PeerPrepException`; `GlobalExceptionHandler`
  (`@RestControllerAdvice`) maps to RFC 7807 `ProblemDetail`. No try/catch-and-log-and-swallow.
- IDs are UUIDv7, generated **app-side** via `com.github.f4b6a3:uuid-creator`
  (Postgres 16 has no native `uuidv7()`; that arrived in PG 18 — don't add the `pg_uuidv7`
  extension). Exposed as strings in DTOs.
- API base path `/api/v1/...`, plural nouns, no verbs in paths
  (`POST /api/v1/queue-entries`, not `/joinQueue`).

### Learning Mode — Explain Modern Java in Comments (IMPORTANT)

The developer last wrote Java 8 (in 2023) and is relearning modern Java through this project.
Claude must act as a teacher, not just a generator:

- **Whenever generated code uses a post-Java-8 feature, add a short `// [Java 21]` comment
  at the first use in that file** explaining (a) what the feature does and (b) what the
  Java 8 equivalent would have been. One or two lines max — explain, don't lecture.
  Features that require this: records, `var`, text blocks, switch expressions / pattern
  matching, sealed interfaces/classes, `instanceof` pattern matching, `List.of()`/`Map.of()`,
  `Optional` chaining beyond basics, virtual threads, `CompletableFuture` compositions.

  ```java
  // [Java 21] record = immutable data class; auto-generates constructor, getters,
  // equals/hashCode/toString. Java 8 equivalent: ~40-line POJO or Lombok @Value.
  public record QueueEntryDto(String id, String userId, String topic, Instant joinedAt) {}

  // [Java 21] switch expression returns a value; arrows replace break/fall-through.
  // Java 8 equivalent: switch statement with break + a mutable local variable.
  String label = switch (status) {
      case PENDING_ACCEPT -> "Waiting for accept";
      case ACTIVE -> "In session";
      case COMPLETED, CANCELLED, NO_SHOW -> "Ended";
  };
  ```

- Same rule for **Spring-specific "magic"** the first time it appears in a module:
  one comment explaining what the annotation/mechanism actually does at runtime
  (e.g., what `@Transactional` proxying means, how `@Scheduled` threads work, what
  Spring Security's filter chain is doing). Subsequent uses in the same module: no comment.
- Don't comment plain Java 8-era code (loops, classes, interfaces, streams, lambdas) —
  the developer knows it. Comment density should stay low; signal over noise.
- At the end of any task that introduced a *new* modern feature for the first time in the
  project, append one line to `docs/JAVA_NOTES.md`:
  `- <feature>: <one-sentence explanation> (first used in <file>)`.
  This file becomes the developer's pre-interview review sheet.
- **Phase 2 exception (pairing engine):** in `matching/`, Claude reviews and explains but
  the developer writes the core logic by hand. If asked to generate matcher code, first
  offer pseudocode + a walkthrough, and generate full code only on explicit confirmation.
  This is the code interviews will drill into; it must be understood, not pasted.

### Database / Migrations
- Schema changes only via new Flyway migrations (`V{n}__description.sql`). Never modify an
  applied migration; never use `ddl-auto` beyond `validate`.
- Every FK gets an index. Use `timestamptz`, `text` (not `varchar(n)`), enums as `text` +
  Java enum with `@Enumerated(EnumType.STRING)`.

### Testing
- Pairing engine changes require a concurrency test: fire N concurrent join requests via
  `ExecutorService` against a Testcontainers Postgres and assert no user appears in two
  sessions and no entry is double-matched. See `MatchingConcurrencyIT` as the pattern.
- Integration tests extend `BaseIntegrationTest` (shared Testcontainers, `@DirtiesContext` avoided).
- Don't mock repositories in integration tests; don't hit real Postgres in unit tests.
- Test names: `methodName_condition_expectedResult`.

### Frontend
- TanStack Query for all server state; no server data in useState/Redux. Query keys in
  `web/src/lib/queryKeys.ts`.
- STOMP client lives in a single `useRealtimeSession` hook; components subscribe through it.
  On any WS event, invalidate the relevant query rather than patching cache manually.
- API client is generated types + thin fetch wrapper in `web/src/api/`; all requests attach
  the JWT from memory (refresh token in httpOnly cookie).

### AI — Minimal by Design (final phase only)
PeerPrep is a **systems project, not an AI project**. The only AI feature is post-session
feedback synthesis, included to demonstrate Spring AI:

- **Feedback synthesis:** async job after both peers submit feedback; structured output
  (Spring AI `BeanOutputConverter`) into a `FeedbackSummary` record. Runs via the existing
  ShedLock scheduler; failures retry max 3x then mark `SYNTHESIS_FAILED` — never block
  the human feedback flow on AI availability.
- LLM calls: timeout 30s, no retries on 4xx, token usage logged. API key via env var
  `OPENAI_API_KEY` only. Prompts in `src/main/resources/prompts/` as text files, not inline.
- **Do not suggest or add other AI features** (AI interviewer, chat, transcript analysis,
  question generation) even if they seem like natural extensions. If the developer asks for
  one, point at this section first and confirm.

### Git
- Conventional commits (`feat:`, `fix:`, `test:`, `chore:`). Small commits; matcher changes
  always paired with their concurrency test in the same commit.
- Never commit secrets. Config via env vars / `application-local.yml` (gitignored).
  `.env.example` documents required vars: `DB_URL, DB_USER, DB_PASS, REDIS_URL, JWT_SECRET`.

## Workflow Guidance for Claude

- Before writing code, check existing patterns in the touched module and mirror them.
- For any change to `matching/` or `session/`: state which invariant(s) (1–5 above) are
  affected and how they're preserved, then write/update the concurrency test, then implement.
- Prefer the smallest change that passes `./mvnw verify`. Don't refactor unrelated code,
  don't add dependencies without asking, don't introduce new architectural patterns
  (CQRS, event sourcing, hexagonal restructure) unprompted.
- When a task is ambiguous between "quick fix" and "proper fix," ask once with both options
  and a recommendation.
- After completing a task, list: files changed, tests added/updated, and the exact commands
  run with their results.

## Current Status / Roadmap

- [x] Phase 1: auth (JWT + refresh rotation), user profiles & preferences CRUD
- [x] Phase 2: queue entries + pairing engine + concurrency tests ⭐ (core generated by Claude on explicit request — study docs/PHASE2_MATCHING_WALKTHROUGH.md before interviews)
- [x] Phase 3: session lifecycle, accept window, no-show jobs (ShedLock)
- [x] Phase 4: STOMP realtime — match-found, session events, presence heartbeat
- [x] Phase 5: feedback exchange, user stats, history + Spring AI feedback synthesis (small, last)
- [x] Phase 6: frontend (queue UI, session room, history), Docker Compose, CI, README
- [x] Matching v2: per-topic lock, language-agnostic topics, wait-time search widening +
      abandoned-entry expiry sweep (the Phase 3 stretch goal), queue stats — see the v2 section
      of docs/PHASE2_MATCHING_WALKTHROUGH.md
- [x] Interview room: seeded question bank (V6), interviewer/candidate rounds with role swap,
      role-based question reveal, single-writer shared pad, question library; UI redesign

Update this checklist as phases complete.
