-- BeatWave Community System: Public Announcements / Changelog + Feature Voting Board
-- Run this once in your Supabase SQL Editor (after suggestions.sql).
--
-- Security model:
--   - Anyone (anon / authenticated) can READ public announcements and the
--     public feature voting board (NO user contact/email PII is ever exposed!).
--   - Posting / deleting announcements requires the server-side admin passcode
--     verified through public._verify_admin_passcode(...).
--   - Upvoting a suggestion increments its votes atomically via RPC.

-- ---------------------------------------------------------------------------
-- 1. Public Announcements / Changelog table
-- ---------------------------------------------------------------------------
create table if not exists public.announcements (
    id bigserial primary key,
    title text not null check (char_length(trim(title)) between 1 and 120),
    body text not null check (char_length(trim(body)) between 1 and 2000),
    tag text not null default 'Update' check (char_length(trim(tag)) between 1 and 32),
    pinned boolean not null default false,
    created_at timestamptz not null default now()
);

-- Upgrade path if announcements table already exists
alter table public.announcements
    add column if not exists pinned boolean not null default false;

create index if not exists idx_announcements_created_at
    on public.announcements (created_at desc);

alter table public.announcements enable row level security;
revoke all on table public.announcements from public, anon, authenticated;
grant select on table public.announcements to anon, authenticated;

drop policy if exists "Allow public announcement reads" on public.announcements;
create policy "Allow public announcement reads"
    on public.announcements
    for select
    to anon, authenticated
    using (true);

-- ---------------------------------------------------------------------------
-- 2. Admin Announcement RPCs (SECURITY DEFINER)
-- ---------------------------------------------------------------------------
drop function if exists public.admin_create_announcement(text, text, text, text);
drop function if exists public.admin_create_announcement(text, text, text, text, boolean);
create or replace function public.admin_create_announcement(
    p_passcode text,
    p_title text,
    p_body text,
    p_tag text default 'Update',
    p_pinned boolean default false
)
returns bigint
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
    v_id bigint;
    v_tag text := coalesce(nullif(btrim(p_tag), ''), 'Update');
begin
    perform public._verify_admin_passcode(p_passcode);

    if char_length(btrim(coalesce(p_title, ''))) < 1 then
        raise exception 'Title is required' using errcode = '22023';
    end if;
    if char_length(btrim(coalesce(p_body, ''))) < 1 then
        raise exception 'Body is required' using errcode = '22023';
    end if;

    insert into public.announcements (title, body, tag, pinned)
    values (left(btrim(p_title), 120), left(btrim(p_body), 2000), left(v_tag, 32), coalesce(p_pinned, false))
    returning id into v_id;

    return v_id;
end;
$$;

create or replace function public.admin_delete_announcement(
    p_passcode text,
    p_id bigint
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
    perform public._verify_admin_passcode(p_passcode);
    delete from public.announcements where id = p_id;
    return found;
end;
$$;

revoke all on function public.admin_create_announcement(text, text, text, text, boolean) from public;
revoke all on function public.admin_delete_announcement(text, bigint) from public;
grant execute on function public.admin_create_announcement(text, text, text, text, boolean) to anon, authenticated;
grant execute on function public.admin_delete_announcement(text, bigint) to anon, authenticated;

-- ---------------------------------------------------------------------------
-- 3. Feature Voting Board (public read without contact PII + atomic upvote)
-- ---------------------------------------------------------------------------
alter table public.suggestions
    add column if not exists votes integer not null default 0,
    add column if not exists admin_note text null;

drop function if exists public.list_public_suggestions(integer);
create or replace function public.list_public_suggestions(
    p_limit integer default 30
)
returns table (
    id text,
    category text,
    title text,
    details text,
    status text,
    votes integer,
    admin_note text,
    created_at timestamptz
)
language sql
security definer
set search_path = public
as $$
    select
        s.id::text,
        s.category::text,
        s.title::text,
        s.details::text,
        s.status::text,
        coalesce(s.votes, 0)::integer,
        s.admin_note::text,
        s.created_at::timestamptz
      from public.suggestions s
     where btrim(coalesce(s.title, '')) <> ''
     order by coalesce(s.votes, 0) desc, s.created_at desc
     limit greatest(1, least(coalesce(p_limit, 30), 100));
$$;

-- Admin-only public reply note on a suggestion (shown on the Feature Voting Board).
create or replace function public.admin_set_suggestion_note(
    p_passcode text,
    p_id text,
    p_note text
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
    perform public._verify_admin_passcode(p_passcode);
    update public.suggestions
       set admin_note = nullif(left(btrim(coalesce(p_note, '')), 240), '')
     where id::text = p_id;
    return found;
end;
$$;

revoke all on function public.admin_set_suggestion_note(text, text, text) from public;
grant execute on function public.admin_set_suggestion_note(text, text, text) to anon, authenticated;

-- Toggle pin status on an existing announcement.
create or replace function public.admin_set_announcement_pinned(
    p_passcode text,
    p_id bigint,
    p_pinned boolean
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
    perform public._verify_admin_passcode(p_passcode);
    update public.announcements
       set pinned = coalesce(p_pinned, false)
     where id = p_id;
    return found;
end;
$$;

revoke all on function public.admin_set_announcement_pinned(text, bigint, boolean) from public;
grant execute on function public.admin_set_announcement_pinned(text, bigint, boolean) to anon, authenticated;

-- ---------------------------------------------------------------------------
-- 4. Live Maintenance / Outage Notice (public read + admin RPC write)
-- ---------------------------------------------------------------------------
create table if not exists public.site_status (
    key text primary key,
    enabled boolean not null default false,
    message text not null default '',
    updated_at timestamptz not null default now()
);

alter table public.site_status enable row level security;
revoke all on table public.site_status from public, anon, authenticated;
grant select on table public.site_status to anon, authenticated;

drop policy if exists "Allow public site status reads" on public.site_status;
create policy "Allow public site status reads"
    on public.site_status
    for select
    to anon, authenticated
    using (true);

insert into public.site_status (key, enabled, message)
values ('maintenance', false, '')
on conflict (key) do nothing;

create or replace function public.admin_set_maintenance_notice(
    p_passcode text,
    p_enabled boolean,
    p_message text
)
returns void
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
    perform public._verify_admin_passcode(p_passcode);
    insert into public.site_status (key, enabled, message, updated_at)
    values ('maintenance', coalesce(p_enabled, false), left(btrim(coalesce(p_message, '')), 240), now())
    on conflict (key) do update
    set enabled = excluded.enabled,
        message = excluded.message,
        updated_at = now();
end;
$$;

revoke all on function public.admin_set_maintenance_notice(text, boolean, text) from public;
grant execute on function public.admin_set_maintenance_notice(text, boolean, text) to anon, authenticated;

create or replace function public.vote_suggestion(
    p_id text
)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    v_votes integer;
begin
    update public.suggestions
       set votes = coalesce(votes, 0) + 1
     where id::text = p_id
    returning votes into v_votes;

    if v_votes is null then
        raise exception 'Suggestion not found' using errcode = 'P0002';
    end if;

    return v_votes;
end;
$$;

revoke all on function public.list_public_suggestions(integer) from public;
revoke all on function public.vote_suggestion(text) from public;
grant execute on function public.list_public_suggestions(integer) to anon, authenticated;
grant execute on function public.vote_suggestion(text) to anon, authenticated;

-- Remove a vote atomically (never drops below 0).
create or replace function public.unvote_suggestion(
    p_id text
)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    v_votes integer;
begin
    update public.suggestions
       set votes = greatest(0, coalesce(votes, 0) - 1)
     where id::text = p_id
    returning votes into v_votes;

    if v_votes is null then
        raise exception 'Suggestion not found' using errcode = 'P0002';
    end if;

    return v_votes;
end;
$$;

-- Admin-only vote reset: pass p_id to reset one item, or null to reset all votes.
create or replace function public.admin_reset_suggestion_votes(
    p_passcode text,
    p_id text default null
)
returns integer
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
    v_count integer;
begin
    perform public._verify_admin_passcode(p_passcode);

    if p_id is null or btrim(p_id) = '' then
        update public.suggestions set votes = 0 where coalesce(votes, 0) <> 0;
    else
        update public.suggestions set votes = 0 where id::text = p_id;
    end if;

    get diagnostics v_count = row_count;
    return v_count;
end;
$$;

revoke all on function public.unvote_suggestion(text) from public;
revoke all on function public.admin_reset_suggestion_votes(text, text) from public;
grant execute on function public.unvote_suggestion(text) to anon, authenticated;
grant execute on function public.admin_reset_suggestion_votes(text, text) to anon, authenticated;
