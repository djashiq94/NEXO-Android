-- Allow a reporter to withdraw only their own still-pending comment report.
begin;

create or replace function public.nexo_content_withdraw_own_comment_report(p_report_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_deleted integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    delete from public.content_reports r
    where r.id = p_report_id
      and r.reporter_id = v_user_id
      and r.comment_id is not null
      and r.status = 'pending';

    get diagnostics v_deleted = row_count;
    return v_deleted > 0;
end;
$function$;

revoke all on function public.nexo_content_withdraw_own_comment_report(uuid) from public, anon;
grant execute on function public.nexo_content_withdraw_own_comment_report(uuid) to authenticated;

commit;
