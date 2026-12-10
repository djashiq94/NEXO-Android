-- NEXO audio/video call session foundation.
-- Provider auth tokens are never stored in Postgres; they are issued on demand
-- by the authenticated nexo-call-session Edge Function.
create table if not exists public.call_sessions (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    provider_meeting_id text not null unique,
    call_type text not null check (call_type in ('audio', 'video')),
    initiated_by uuid not null references public.profiles(id) on delete restrict,
    status text not null default 'ringing'
        check (status in ('ringing', 'active', 'ended', 'cancelled', 'declined', 'missed')),
    created_at timestamptz not null default now(),
    started_at timestamptz,
    ended_at timestamptz,
    ended_by uuid references public.profiles(id) on delete set null
);

create table if not exists public.call_participants (
    id uuid primary key default gen_random_uuid(),
    call_id uuid not null references public.call_sessions(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    status text not null default 'invited'
        check (status in ('invited', 'joined', 'declined', 'left', 'missed')),
    invited_at timestamptz not null default now(),
    joined_at timestamptz,
    left_at timestamptz,
    unique (call_id, user_id)
);

create index if not exists call_sessions_conversation_created_idx
    on public.call_sessions (conversation_id, created_at desc);
create index if not exists call_participants_user_status_idx
    on public.call_participants (user_id, status, invited_at desc);
create index if not exists call_participants_call_idx
    on public.call_participants (call_id);

alter table public.call_sessions enable row level security;
alter table public.call_participants enable row level security;

revoke all on public.call_sessions from anon, authenticated;
revoke all on public.call_participants from anon, authenticated;
grant select on public.call_sessions to authenticated;
grant select on public.call_participants to authenticated;

drop policy if exists "call_sessions_select_participants" on public.call_sessions;
create policy "call_sessions_select_participants"
on public.call_sessions
for select
to authenticated
using (
    exists (
        select 1
        from public.call_participants cp
        where cp.call_id = call_sessions.id
          and cp.user_id = (select auth.uid())
    )
);

drop policy if exists "call_participants_select_self" on public.call_participants;
create policy "call_participants_select_self"
on public.call_participants
for select
to authenticated
using (user_id = (select auth.uid()));

-- Realtime is used only to notify each member about their own incoming call row.
do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
       and not exists (
           select 1 from pg_publication_tables
           where pubname = 'supabase_realtime'
             and schemaname = 'public'
             and tablename = 'call_participants'
       ) then
        alter publication supabase_realtime add table public.call_participants;
    end if;
end
$$;
