-- content_reports has its own id space; moderation audit report_id is
-- intentionally reserved for message_reports, so content reports use target_id.
begin;

create or replace function public.nexo_moderation_review_content_report(
  p_report_id uuid,
  p_new_status text,
  p_resolution_note text default null
)
returns boolean
language plpgsql
security definer
set search_path=''
as $$
declare
  v_user_id uuid:=auth.uid();
  v_old_status text;
begin
  if v_user_id is null or not public.nexo_moderation_is_platform_admin() then
    raise exception 'Administrator permission required' using errcode='42501';
  end if;
  if p_new_status not in ('reviewing','resolved','dismissed') then
    raise exception 'Invalid review status' using errcode='22023';
  end if;
  if p_resolution_note is not null and char_length(p_resolution_note)>2000 then
    raise exception 'Resolution note is too long' using errcode='22023';
  end if;

  select r.status into v_old_status
  from public.content_reports r where r.id=p_report_id for update;
  if not found then raise exception 'Report not found' using errcode='P0002'; end if;
  if v_old_status in ('resolved','dismissed') then
    raise exception 'This report has already been closed' using errcode='22023';
  end if;

  update public.content_reports
  set status=p_new_status,reviewed_by=v_user_id,reviewed_at=pg_catalog.now(),
      resolution_note=nullif(pg_catalog.btrim(p_resolution_note),'')
  where id=p_report_id;

  insert into public.nexo_moderation_audit_log(
    actor_id,action_type,target_type,target_id,reason,metadata
  ) values(
    v_user_id,'content_report_status_changed','content_report',p_report_id,
    p_resolution_note,
    pg_catalog.jsonb_build_object('old_status',v_old_status,'new_status',p_new_status)
  );
  return true;
end;
$$;

commit;
