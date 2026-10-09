-- Interview room: question bank, per-round question assignment, shared candidate pads.

create table questions (
    id         uuid primary key,
    topic      text not null,
    difficulty text not null,
    title      text not null,
    prompt     text not null,
    -- Newline-separated lists; the API splits them. Interviewer-only until the round is over.
    hints      text not null,
    rubric     text not null,
    follow_ups text not null,
    created_at timestamptz not null
);

create index idx_questions_topic_difficulty on questions (topic, difficulty);

-- Round 1: user_a interviews user_b. Round 2: roles swap. Questions are assigned when the
-- session goes ACTIVE (not at match time — keeps the pairing transaction lean).
alter table sessions add column round1_question_id uuid references questions (id);
alter table sessions add column round2_question_id uuid references questions (id);
alter table sessions add column current_round int;
alter table sessions add column round_started_at timestamptz;

create index idx_sessions_round1_question_id on sessions (round1_question_id);
create index idx_sessions_round2_question_id on sessions (round2_question_id);

-- One pad per (session, round), written only by that round's candidate. version drives
-- optimistic concurrency: writes are "update ... where version = :base".
create table session_pads (
    id         uuid primary key,
    session_id uuid not null references sessions (id),
    round      int  not null check (round in (1, 2)),
    content    text not null,
    version    bigint not null,
    updated_by uuid references users (id),
    updated_at timestamptz not null,
    unique (session_id, round)
);

create index idx_session_pads_updated_by on session_pads (updated_by);
