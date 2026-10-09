-- Phase 5: per-participant feedback and AI-synthesized joint summaries.

create table session_feedback (
    id           uuid primary key,
    session_id   uuid not null references sessions (id),
    author_id    uuid not null references users (id),
    rating       int  not null check (rating between 1 and 5),
    strengths    text not null,
    improvements text not null,
    created_at   timestamptz not null,
    unique (session_id, author_id)
);

create index idx_session_feedback_session_id on session_feedback (session_id);
create index idx_session_feedback_author_id on session_feedback (author_id);

create table feedback_summaries (
    session_id   uuid primary key references sessions (id),
    status       text not null,
    attempts     int  not null default 0,
    summary      text,
    action_items text,
    updated_at   timestamptz not null
);

-- The synthesis job scans only rows still worth retrying.
create index idx_feedback_summaries_pending on feedback_summaries (status) where status = 'PENDING';
