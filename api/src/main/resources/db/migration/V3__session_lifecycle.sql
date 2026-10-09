-- Phase 3: accept window, lifecycle timestamps, ShedLock coordination table.

alter table sessions add column accept_deadline timestamptz not null default now();
alter table sessions alter column accept_deadline drop default;
alter table sessions add column user_a_accepted_at timestamptz;
alter table sessions add column user_b_accepted_at timestamptz;
alter table sessions add column started_at timestamptz;
alter table sessions add column ended_at timestamptz;

-- The expiry job scans only overdue PENDING_ACCEPT rows.
create index idx_sessions_pending_deadline
    on sessions (accept_deadline)
    where status = 'PENDING_ACCEPT';

-- ShedLock: one row per named job; whichever instance grabs the row runs the job.
create table shedlock (
    name       text primary key,
    lock_until timestamptz not null,
    locked_at  timestamptz not null,
    locked_by  text not null
);
