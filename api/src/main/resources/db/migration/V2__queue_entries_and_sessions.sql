-- Phase 2: matchmaking queue + minimal sessions (lifecycle columns arrive in Phase 3).

create table sessions (
    id         uuid primary key,
    user_a     uuid not null references users (id),
    user_b     uuid not null references users (id),
    topic      text not null,
    difficulty text not null,
    language   text not null,
    status     text not null,
    version    bigint not null default 0,
    created_at timestamptz not null
);

create index idx_sessions_user_a on sessions (user_a);
create index idx_sessions_user_b on sessions (user_b);

create table queue_entries (
    id                 uuid primary key,
    user_id            uuid not null references users (id) on delete cascade,
    topic              text not null,
    difficulty         text not null,
    language           text not null,
    status             text not null,
    joined_at          timestamptz not null,
    matched_session_id uuid references sessions (id),
    created_at         timestamptz not null
);

-- Invariant 1: at most one active (WAITING) entry per user, enforced by the database.
create unique index uq_queue_entries_one_waiting_per_user
    on queue_entries (user_id)
    where status = 'WAITING';

create index idx_queue_entries_user_id on queue_entries (user_id);
create index idx_queue_entries_matched_session_id on queue_entries (matched_session_id);

-- Candidate scan: oldest compatible WAITING entry per criteria bucket.
create index idx_queue_entries_waiting_bucket
    on queue_entries (topic, difficulty, language, joined_at)
    where status = 'WAITING';
