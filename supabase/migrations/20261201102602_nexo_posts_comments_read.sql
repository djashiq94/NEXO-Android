-- Read comments only when the caller can view the parent post.
-- The exposed RPC is SECURITY INVOKER; its narrowly-scoped helper lives outside public.
begin;

create schema if not exists nexo_internal;
revoke all on schema nexo_internal from public, anon;
grant usage on schema nexo_internal to authenticated;

create or replace function nexo_internal.nexo_posts_get_comments(
    p_post_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table(
    comment_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    body text,
    created_at timestamptz,
    is_own_comment boolean
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    return query
    select
        c.id,
        c.author_id,
        btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')),
        pr.username::text,
        pr.profile_photo_url,
        c.body,
        c.created_at,
        c.author_id = v_user_id
    from public.post_comments c
    join public.posts p on p.id = c.post_id
    join public.profiles pr on pr.id = c.author_id
    where c.post_id = p_post_id
      and c.status = 'active'
      and p.status = 'active'
      and p.deleted_at is null
      and (
        p.author_id = v_user_id
        or p.visibility = 'public'
        or (
          p.visibility = 'friends'
          and exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_user_id and f.user_two_id = p.author_id)
               or (f.user_two_id = v_user_id and f.user_one_id = p.author_id)
          )
        )
        or (
          p.visibility = 'followers'
          and exists (
            select 1 from public.user_follows uf
            where uf.follower_id = v_user_id
              and uf.following_id = p.author_id
          )
        )
      )
    order by c.created_at asc, c.id asc
    limit greatest(1, least(coalesce(p_limit, 50), 100))
    offset greatest(coalesce(p_offset, 0), 0);
end;
$$;

revoke all on function nexo_internal.nexo_posts_get_comments(uuid, integer, integer)
  from public, anon;
grant execute on function nexo_internal.nexo_posts_get_comments(uuid, integer, integer)
  to authenticated;

create or replace function public.nexo_posts_get_comments(
    p_post_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table(
    comment_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    body text,
    created_at timestamptz,
    is_own_comment boolean
)
language sql
stable
security invoker
set search_path = ''
as $$
    select *
    from nexo_internal.nexo_posts_get_comments(p_post_id, p_limit, p_offset);
$$;

revoke all on function public.nexo_posts_get_comments(uuid, integer, integer)
  from public, anon;
grant execute on function public.nexo_posts_get_comments(uuid, integer, integer)
  to authenticated;

commit;
