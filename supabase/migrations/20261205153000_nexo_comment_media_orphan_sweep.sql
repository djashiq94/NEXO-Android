-- Service-role-only lookup for abandoned comment media uploads.
begin;

create or replace function public.nexo_comments_get_orphan_media_paths(
    p_older_than timestamptz,
    p_limit integer default 100
)
returns table(storage_path text)
language plpgsql
stable
security definer
set search_path = ''
as $function$
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'Service role required' using errcode = '42501';
    end if;
    if p_older_than is null or p_limit is null or p_limit not between 1 and 100 then
        raise exception 'Invalid cleanup window' using errcode = '22023';
    end if;

    return query
    select o.name
    from storage.objects o
    where o.bucket_id = 'nexo-comment-media'
      and o.created_at < p_older_than
      and not exists (
          select 1
          from public.post_comment_attachments a
          where a.storage_bucket = 'nexo-comment-media'
            and a.storage_path = o.name
      )
      and not exists (
          select 1
          from public.post_comment_media_cleanup_queue q
          where q.storage_path = o.name
      )
    order by o.created_at asc, o.name asc
    limit p_limit;
end;
$function$;

revoke all on function public.nexo_comments_get_orphan_media_paths(timestamptz, integer)
    from public, anon, authenticated;
grant execute on function public.nexo_comments_get_orphan_media_paths(timestamptz, integer)
    to service_role;

commit;
