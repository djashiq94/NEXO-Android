-- Durable Cloudflare RealtimeKit meeting cleanup.
-- Every transition into a terminal call status is recorded transactionally.
create table if not exists public.call_provider_cleanup_jobs (
    id uuid primary key default gen_random_uuid(),
    call_id uuid not null unique references public.call_sessions(id) on delete cascade,
    provider_meeting_id text not null,
    status text not null default 'pending'
        check (status in ('pending', 'processing', 'completed', 'failed')),
    attempts integer not null default 0
        check (attempts >= 0 and attempts <= 12),
    next_attempt_at timestamptz not null default now(),
    locked_at timestamptz,
    last_error text,
    created_at timestamptz not null default now(),
    completed_at timestamptz
);

create index if not exists call_provider_cleanup_due_idx
    on public.call_provider_cleanup_jobs (next_attempt_at, created_at)
    where status in ('pending', 'processing');

alter table public.call_provider_cleanup_jobs enable row level security;
revoke all on table public.call_provider_cleanup_jobs from public, anon, authenticated;
grant select, insert, update, delete on table public.call_provider_cleanup_jobs to service_role;

create or replace function public.nexo_call_queue_provider_cleanup()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if old.status in ('ringing', 'active')
       and new.status in ('ended', 'cancelled', 'declined', 'missed')
       and new.provider_meeting_id is not null then
        insert into public.call_provider_cleanup_jobs (call_id, provider_meeting_id)
        values (new.id, new.provider_meeting_id)
        on conflict (call_id) do nothing;
    end if;
    return new;
end;
$$;

revoke all on function public.nexo_call_queue_provider_cleanup() from public, anon, authenticated;

drop trigger if exists nexo_call_provider_cleanup_enqueue on public.call_sessions;
create trigger nexo_call_provider_cleanup_enqueue
after update of status on public.call_sessions
for each row
when (old.status is distinct from new.status)
execute function public.nexo_call_queue_provider_cleanup();

-- Backfill terminal meetings from the already-deployed best-effort cleanup
-- period. Deactivating an already-inactive or expired provider meeting is safe.
insert into public.call_provider_cleanup_jobs (call_id, provider_meeting_id)
select id, provider_meeting_id
from public.call_sessions
where status in ('ended', 'cancelled', 'declined', 'missed')
  and provider_meeting_id is not null
on conflict (call_id) do nothing;

create or replace function public.nexo_call_cleanup_claim(p_batch_size integer default 10)
returns table(id uuid, provider_meeting_id text, attempts integer)
language plpgsql
security definer
set search_path = ''
as $$
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'not authorized';
    end if;

    return query
    with candidates as (
        select j.id
        from public.call_provider_cleanup_jobs j
        where j.attempts < 12
          and (
              (j.status = 'pending' and j.next_attempt_at <= now())
              or
              (j.status = 'processing' and j.locked_at <= now() - interval '5 minutes')
          )
        order by j.created_at
        for update skip locked
        limit greatest(1, least(coalesce(p_batch_size, 10), 25))
    )
    update public.call_provider_cleanup_jobs j
       set status = 'processing',
           attempts = j.attempts + 1,
           locked_at = now()
      from candidates c
     where j.id = c.id
    returning j.id, j.provider_meeting_id, j.attempts;
end;
$$;

create or replace function public.nexo_call_cleanup_complete(p_job_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_count integer;
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'not authorized';
    end if;

    update public.call_provider_cleanup_jobs
       set status = 'completed',
           completed_at = now(),
           locked_at = null,
           last_error = null
     where id = p_job_id
       and status = 'processing';
    get diagnostics v_count = row_count;
    return v_count = 1;
end;
$$;

create or replace function public.nexo_call_cleanup_fail(
    p_job_id uuid,
    p_error text,
    p_retryable boolean default true
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_count integer;
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'not authorized';
    end if;

    update public.call_provider_cleanup_jobs
       set status = case
               when coalesce(p_retryable, true) and attempts < 12 then 'pending'
               else 'failed'
           end,
           next_attempt_at = now() + make_interval(
               mins => least(60, (power(2, greatest(attempts - 1, 0)))::integer)
           ),
           locked_at = null,
           last_error = left(coalesce(p_error, 'Provider cleanup failed'), 500)
     where id = p_job_id
       and status = 'processing';
    get diagnostics v_count = row_count;
    return v_count = 1;
end;
$$;

revoke all on function public.nexo_call_cleanup_claim(integer) from public, anon, authenticated;
revoke all on function public.nexo_call_cleanup_complete(uuid) from public, anon, authenticated;
revoke all on function public.nexo_call_cleanup_fail(uuid, text, boolean) from public, anon, authenticated;
grant execute on function public.nexo_call_cleanup_claim(integer) to service_role;
grant execute on function public.nexo_call_cleanup_complete(uuid) to service_role;
grant execute on function public.nexo_call_cleanup_fail(uuid, text, boolean) to service_role;

-- Use the existing Vault-held project URL and service-role key. Do not store
-- credentials in this migration or directly edit cron.job.
select cron.unschedule(jobid)
from cron.job
where jobname = 'nexo-call-provider-cleanup-every-minute';

select cron.schedule(
    'nexo-call-provider-cleanup-every-minute',
    '* * * * *',
    $job$
    select net.http_post(
        url := rtrim(
            (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_supabase_url'),
            '/'
        ) || '/functions/v1/nexo-call-cleanup-worker',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'Authorization', 'Bearer ' || (
                select decrypted_secret
                from vault.decrypted_secrets
                where name = 'nexo_push_worker_service_role_key'
            ),
            'apikey', (
                select decrypted_secret
                from vault.decrypted_secrets
                where name = 'nexo_push_worker_service_role_key'
            )
        ),
        body := '{"batch_size":10}'::jsonb
    );
    $job$
);
