-- Restore the legacy offset feed's shared privacy boundary without changing
-- its authenticated RPC signature or 11-column response contract.
-- This is a forward-only replacement; do not replay the tracked-only posts baseline.

begin;

create or replace function public.nexo_posts_get_feed(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    post_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    content text,
    visibility text,
    created_at timestamptz,
    reaction_count bigint,
    comment_count bigint,
    viewer_reaction text
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
begin
    if v_viewer_id is null then
        return;
    end if;

    -- Match the cursor RPC's active-viewer boundary. SECURITY DEFINER bypasses
    -- table RLS, so the caller's profile status must be checked explicitly.
    if not exists (
        select 1
          from public.profiles viewer_profile
         where viewer_profile.id = v_viewer_id
           and viewer_profile.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    return query
    select
        p.id,
        p.author_id,
        case
            when p.author_id = v_viewer_id
              or coalesce(author_priv.allow_name_discovery, false)
            then pg_catalog.btrim(
                coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')
            )
            else 'NEXO member'
        end,
        case
            when p.author_id = v_viewer_id
              or coalesce(author_priv.allow_username_discovery, false)
            then pr.username::text
            else null::text
        end,
        case
            when p.author_id = v_viewer_id
              or author_priv.profile_visibility = 'public'
              or (
                  author_priv.profile_visibility = 'friends'
                  and exists (
                      select 1
                        from public.friendships f
                       where (f.user_one_id = v_viewer_id and f.user_two_id = p.author_id)
                          or (f.user_one_id = p.author_id and f.user_two_id = v_viewer_id)
                  )
              )
            then pr.profile_photo_url::text
            else null::text
        end,
        p.content,
        p.visibility,
        p.created_at,
        (
            select pg_catalog.count(*)
              from public.post_reactions r
             where r.post_id = p.id
        ),
        (
            select pg_catalog.count(*)
              from public.post_comments c
             where c.post_id = p.id
               and c.status = 'active'
        ),
        (
            select r.reaction
              from public.post_reactions r
             where r.post_id = p.id
               and r.user_id = v_viewer_id
             limit 1
        )
      from public.posts p
      join public.profiles pr
        on pr.id = p.author_id
      left join public.profile_privacy author_priv
        on author_priv.user_id = pr.id
     where p.status = 'active'
       and p.deleted_at is null
       and pr.account_status = 'active'
       and public.nexo_posts_can_view_post(p.id)
     order by p.created_at desc, p.id desc
     limit greatest(1, least(coalesce(p_limit, 30), 50))
    offset greatest(coalesce(p_offset, 0), 0);
end;
$function$;

revoke all on function public.nexo_posts_get_feed(integer, integer)
    from public, anon;
grant execute on function public.nexo_posts_get_feed(integer, integer)
    to authenticated, service_role;

comment on function public.nexo_posts_get_feed(integer, integer)
    is 'Deprecated offset feed retained for compatibility; uses the shared post audience, mutual-block, profile-lock, active-author, and recursive-share visibility boundary.';

commit;
