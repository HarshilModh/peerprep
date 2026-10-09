-- Phase 1 baseline: identity, refresh tokens, matchmaking preferences.

create table users (
    id            uuid primary key,
    email         text not null unique,
    password_hash text not null,
    display_name  text not null,
    created_at    timestamptz not null,
    updated_at    timestamptz not null
);

create table refresh_tokens (
    id          uuid primary key,
    user_id     uuid not null references users (id) on delete cascade,
    token_hash  text not null unique,
    expires_at  timestamptz not null,
    revoked_at  timestamptz,
    replaced_by uuid references refresh_tokens (id),
    created_at  timestamptz not null
);

create index idx_refresh_tokens_user_id on refresh_tokens (user_id);
create index idx_refresh_tokens_replaced_by on refresh_tokens (replaced_by);

create table user_preferences (
    user_id      uuid primary key references users (id) on delete cascade,
    topic        text not null,
    difficulty   text not null,
    language     text not null,
    timezone     text not null,
    window_start time not null,
    window_end   time not null,
    updated_at   timestamptz not null
);
