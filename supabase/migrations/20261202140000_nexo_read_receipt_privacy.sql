-- Let each member hide their read receipts without disabling internal read tracking.
alter table public.message_privacy_settings
  add column if not exists show_read_receipts boolean not null default true;

drop policy if exists "Users can view permitted message receipts" on public.message_receipts;

create policy "Users can view permitted message receipts"
on public.message_receipts
for select
to authenticated
using (
  public.nexo_messaging_can_view_message(message_id)
  and (
    user_id = (select auth.uid())
    or coalesce(
      (
        select mps.show_read_receipts
        from public.message_privacy_settings mps
        where mps.user_id = message_receipts.user_id
      ),
      true
    )
  )
);

create or replace function public.nexo_messaging_update_read_receipts(
  p_show_read_receipts boolean
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;
  if p_show_read_receipts is null then
    raise exception 'Read receipt preference is required' using errcode = '22023';
  end if;
  if not exists (
    select 1 from public.profiles p
    where p.id = v_user_id and p.account_status = 'active'
  ) then
    raise exception 'Active profile required' using errcode = '42501';
  end if;

  insert into public.message_privacy_settings (
    user_id, show_read_receipts, updated_at
  )
  values (v_user_id, p_show_read_receipts, pg_catalog.now())
  on conflict (user_id)
  do update set
    show_read_receipts = excluded.show_read_receipts,
    updated_at = pg_catalog.now();

  return true;
end;
$function$;

revoke all on function public.nexo_messaging_update_read_receipts(boolean) from public, anon;
grant execute on function public.nexo_messaging_update_read_receipts(boolean) to authenticated;
