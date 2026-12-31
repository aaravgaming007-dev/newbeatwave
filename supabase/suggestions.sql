-- BeatWave Feedback & Suggestions schema + locked-down Admin Panel RPCs
-- Run this once in your Supabase SQL Editor.
--
-- Security model:
--   - Anonymous / authenticated clients can INSERT into public.suggestions
--     (with basic validation checks).
--   - Direct SELECT / UPDATE / DELETE on public.suggestions are DENIED to
--     anonymous and authenticated clients so optional user contact info stays private.
--   - public.admin_settings has RLS enabled with no client policies and no grants.
--   - Admin actions run through SECURITY DEFINER RPC functions that verify the
--     salted SHA-256 hash of the admin passcode server-side before operating.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- 1. Suggestions & Bug Reports table
-- ---------------------------------------------------------------------------
create table if not exists public.suggestions (
    id uuid primary key default gen_random_uuid(),
    category text not null check (category in ('Feature', 'Bug', 'Design', 'Other')),
    title text not null check (char_length(trim(title)) between 1 and 120),
    details text not null check (char_length(trim(details)) between 1 and 1500),
    contact text null check (contact is null or char_length(contact) <= 120),
    app_version text null check (app_version is null or char_length(app_version) <= 40),
    status text not null default 'open' check (status in ('open', 'reviewed', 'resolved')),
    created_at timestamptz not null default now()
);

-- Upgrade path if an older public.suggestions table already exists in Supabase
alter table public.suggestions
    add column if not exists category text not null default 'Other',
    add column if not exists title text not null default '',
    add column if not exists details text not null default '',
    add column if not exists contact text null,
    add column if not exists app_version text null,
    add column if not exists status text not null default 'open',
    add column if not exists created_at timestamptz not null default now();

create index if not exists idx_suggestions_created_at
    on public.suggestions (created_at desc);

alter table public.suggestions enable row level security;

revoke all on table public.suggestions from public, anon, authenticated;
grant insert on table public.suggestions to anon, authenticated;

drop policy if exists "Allow anonymous suggestion inserts" on public.suggestions;
create policy "Allow anonymous suggestion inserts"
    on public.suggestions
    for insert
    to anon, authenticated
    with check (
        category in ('Feature', 'Bug', 'Design', 'Other')
        and char_length(trim(title)) between 1 and 120
        and char_length(trim(details)) between 1 and 1500
        and (contact is null or char_length(contact) <= 120)
        and (app_version is null or char_length(app_version) <= 40)
        and status = 'open'
    );

-- ---------------------------------------------------------------------------
-- 2. Locked-down admin settings table (no anonymous/authenticated access)
-- ---------------------------------------------------------------------------
create table if not exists public.admin_settings (
    key text primary key,
    value text not null,
    updated_at timestamptz not null default now()
);

alter table public.admin_settings enable row level security;
revoke all on table public.admin_settings from public, anon, authenticated;

-- Placeholder row. Replace the value using the query below (do NOT commit your
-- real password to version control):
--
--   update public.admin_settings
--   set value = encode(extensions.digest('bw_admin_v1_salt:' || 'YOUR_ADMIN_PASSWORD', 'sha256'), 'hex'),
--       updated_at = now()
--   where key = 'admin_passcode_sha256';
insert into public.admin_settings (key, value)
values ('admin_passcode_sha256', 'REPLACE_WITH_SALTED_SHA256_HEX')
on conflict (key) do nothing;

-- ---------------------------------------------------------------------------
-- 3. Internal passcode verifier (not callable by clients)
-- ---------------------------------------------------------------------------
create or replace function public._verify_admin_passcode(p_passcode text)
returns void
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
    v_expected text;
    v_candidate text;
begin
    if p_passcode is null or btrim(p_passcode) = '' then
        raise exception 'Unauthorized' using errcode = '42501';
    end if;

    select lower(btrim(value))
      into v_expected
      from public.admin_settings
     where key = 'admin_passcode_sha256';

    if v_expected is null
       or v_expected = ''
       or v_expected = lower('REPLACE_WITH_SALTED_SHA256_HEX') then
        raise exception 'Admin passcode is not configured on the server' using errcode = '42501';
    end if;

    v_candidate := encode(digest('bw_admin_v1_salt:' || p_passcode, 'sha256'), 'hex');

    if v_candidate <> v_expected then
        raise exception 'Unauthorized' using errcode = '42501';
    end if;
end;
$$;

revoke all on function public._verify_admin_passcode(text) from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- 4. Admin RPC functions (SECURITY DEFINER)
-- ---------------------------------------------------------------------------
-- Drop old uuid-typed signatures if they exist so return/param type changes succeed.
drop function if exists public.admin_list_suggestions(text, text, text);
drop function if exists public.admin_update_suggestion_status(text, uuid, text);
drop function if exists public.admin_update_suggestion_status(text, text, text);
drop function if exists public.admin_delete_suggestion(text, uuid);
drop function if exists public.admin_delete_suggestion(text, text);

create or replace function public.admin_list_suggestions(
    p_passcode text,
    p_category text default null,
    p_status text default null
)
returns table (
    id text,
    category text,
    title text,
    details text,
    contact text,
    app_version text,
    status text,
    created_at timestamptz
)
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
    v_category text := nullif(btrim(coalesce(p_category, '')), '');
    v_status text := nullif(lower(btrim(coalesce(p_status, ''))), '');
begin
    perform public._verify_admin_passcode(p_passcode);

    if v_category is not null and lower(v_category) = 'all' then
        v_category := null;
    end if;

    if v_status is not null and v_status = 'all' then
        v_status := null;
    end if;

    return query
    select
        s.id::text,
        s.category::text,
        s.title::text,
        s.details::text,
        s.contact::text,
        s.app_version::text,
        s.status::text,
        s.created_at::timestamptz
      from public.suggestions s
     where (v_category is null or lower(s.category::text) = lower(v_category))
       and (v_status is null or lower(s.status::text) = v_status)
     order by s.created_at desc
     limit 500;
end;
$$;

create or replace function public.admin_update_suggestion_status(
    p_passcode text,
    p_id text,
    p_status text
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
    v_status text := lower(btrim(coalesce(p_status, '')));
begin
    perform public._verify_admin_passcode(p_passcode);

    if v_status not in ('open', 'reviewed', 'resolved') then
        raise exception 'Invalid status: %', p_status using errcode = '22023';
    end if;

    update public.suggestions
       set status = v_status
     where id::text = p_id;

    return found;
end;
$$;

create or replace function public.admin_delete_suggestion(
    p_passcode text,
    p_id text
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
    perform public._verify_admin_passcode(p_passcode);

    delete from public.suggestions
     where id::text = p_id;

    return found;
end;
$$;

revoke all on function public.admin_list_suggestions(text, text, text) from public;
revoke all on function public.admin_update_suggestion_status(text, text, text) from public;
revoke all on function public.admin_delete_suggestion(text, text) from public;

grant execute on function public.admin_list_suggestions(text, text, text) to anon, authenticated;
grant execute on function public.admin_update_suggestion_status(text, text, text) to anon, authenticated;
grant execute on function public.admin_delete_suggestion(text, text) to anon, authenticated;
