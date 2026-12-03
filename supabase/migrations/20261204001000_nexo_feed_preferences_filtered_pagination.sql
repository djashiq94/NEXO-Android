begin;

create or replace function public.nexo_posts_get_feed_scoped(
  p_limit integer default 30,p_offset integer default 0,p_scope text default 'all'
)
returns table(
  post_id uuid,author_id uuid,author_name text,username text,profile_photo_url text,
  content text,visibility text,created_at timestamptz,reaction_count bigint,comment_count bigint,
  viewer_reaction text,shared_post_id uuid,shared_author_name text,shared_content text,shared_created_at timestamptz
)
language plpgsql stable security definer set search_path=''
as $$
declare
  v_viewer uuid:=auth.uid(); v_raw_offset integer:=0; v_batch_count integer;
  v_skipped integer:=0; v_returned integer:=0; v_row record;
begin
  if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
  if p_limit is null or p_limit not between 1 and 50 or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid feed page' using errcode='22023';
  end if;
  if p_scope is null or p_scope not in ('all','friends','following') then
    raise exception 'Invalid feed scope' using errcode='22023';
  end if;
  if not exists(select 1 from public.profiles p where p.id=v_viewer and p.account_status='active') then
    raise exception 'Active profile required' using errcode='42501';
  end if;
  loop
    select pg_catalog.count(*) into v_batch_count from public.nexo_posts_get_feed_scoped_base(50,v_raw_offset,p_scope);
    exit when v_batch_count=0;
    for v_row in
      select b.post_id,b.author_id,b.author_name,b.username,b.profile_photo_url,b.content,b.visibility,
        b.created_at,b.reaction_count,b.comment_count,b.viewer_reaction,b.shared_post_id,
        b.shared_author_name,b.shared_content,b.shared_created_at
      from public.nexo_posts_get_feed_scoped_base(50,v_raw_offset,p_scope) b
      left join public.feed_post_feedback f on f.viewer_id=v_viewer and f.post_id=b.post_id
      where coalesce(f.action,'')<>'hide'
        and not exists(select 1 from public.feed_member_snoozes s
          where s.viewer_id=v_viewer and s.member_id=b.author_id and s.snoozed_until>pg_catalog.now())
      order by b.created_at desc,b.post_id desc
    loop
      if v_skipped<p_offset then v_skipped:=v_skipped+1;
      else
        post_id:=v_row.post_id; author_id:=v_row.author_id; author_name:=v_row.author_name;
        username:=v_row.username; profile_photo_url:=v_row.profile_photo_url; content:=v_row.content;
        visibility:=v_row.visibility; created_at:=v_row.created_at; reaction_count:=v_row.reaction_count;
        comment_count:=v_row.comment_count; viewer_reaction:=v_row.viewer_reaction;
        shared_post_id:=v_row.shared_post_id; shared_author_name:=v_row.shared_author_name;
        shared_content:=v_row.shared_content; shared_created_at:=v_row.shared_created_at;
        return next;
        v_returned:=v_returned+1;
        if v_returned>=p_limit then return; end if;
      end if;
    end loop;
    exit when v_batch_count<50 or v_raw_offset>=10000;
    v_raw_offset:=v_raw_offset+50;
  end loop;
  return;
end;
$$;

create or replace function public.nexo_posts_get_feed_recommended(
  p_limit integer default 30,p_offset integer default 0
)
returns table(
  post_id uuid,author_id uuid,author_name text,username text,profile_photo_url text,
  content text,visibility text,created_at timestamptz,reaction_count bigint,comment_count bigint,
  viewer_reaction text,shared_post_id uuid,shared_author_name text,shared_content text,
  shared_created_at timestamptz,recommendation_reason text,is_suggested boolean
)
language plpgsql stable security definer set search_path=''
as $$
declare
  v_viewer uuid:=auth.uid(); v_raw_offset integer:=0; v_batch_count integer;
  v_skipped integer:=0; v_returned integer:=0; v_row record;
begin
  if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
  if p_limit is null or p_limit not between 1 and 50 or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid feed page' using errcode='22023';
  end if;
  if not exists(select 1 from public.profiles p where p.id=v_viewer and p.account_status='active') then
    raise exception 'Active profile required' using errcode='42501';
  end if;
  loop
    select pg_catalog.count(*) into v_batch_count from public.nexo_posts_get_feed_recommended_base(50,v_raw_offset);
    exit when v_batch_count=0;
    for v_row in
      select b.post_id,b.author_id,b.author_name,b.username,b.profile_photo_url,b.content,b.visibility,
        b.created_at,b.reaction_count,b.comment_count,b.viewer_reaction,b.shared_post_id,
        b.shared_author_name,b.shared_content,b.shared_created_at,
        case when f.action='show_more' then 'You asked to see more like this'
             when f.action='show_less' then 'Adjusted to show less like this'
             else b.recommendation_reason end as recommendation_reason,
        b.is_suggested
      from public.nexo_posts_get_feed_recommended_base(50,v_raw_offset) b
      left join public.feed_post_feedback f on f.viewer_id=v_viewer and f.post_id=b.post_id
      where coalesce(f.action,'')<>'hide'
        and not exists(select 1 from public.feed_member_snoozes s
          where s.viewer_id=v_viewer and s.member_id=b.author_id and s.snoozed_until>pg_catalog.now())
      order by
        case when exists(select 1 from public.feed_member_favorites fav
          where fav.viewer_id=v_viewer and fav.member_id=b.author_id) then 0 else 1 end,
        case f.action when 'show_more' then 0 when 'show_less' then 2 else 1 end,
        b.created_at desc,b.post_id desc
    loop
      if v_skipped<p_offset then v_skipped:=v_skipped+1;
      else
        post_id:=v_row.post_id; author_id:=v_row.author_id; author_name:=v_row.author_name;
        username:=v_row.username; profile_photo_url:=v_row.profile_photo_url; content:=v_row.content;
        visibility:=v_row.visibility; created_at:=v_row.created_at; reaction_count:=v_row.reaction_count;
        comment_count:=v_row.comment_count; viewer_reaction:=v_row.viewer_reaction;
        shared_post_id:=v_row.shared_post_id; shared_author_name:=v_row.shared_author_name;
        shared_content:=v_row.shared_content; shared_created_at:=v_row.shared_created_at;
        recommendation_reason:=v_row.recommendation_reason; is_suggested:=v_row.is_suggested;
        return next;
        v_returned:=v_returned+1;
        if v_returned>=p_limit then return; end if;
      end if;
    end loop;
    exit when v_batch_count<50 or v_raw_offset>=10000;
    v_raw_offset:=v_raw_offset+50;
  end loop;
  return;
end;
$$;

revoke all on function public.nexo_posts_get_feed_scoped(integer,integer,text) from public,anon;
grant execute on function public.nexo_posts_get_feed_scoped(integer,integer,text) to authenticated;
revoke all on function public.nexo_posts_get_feed_recommended(integer,integer) from public,anon;
grant execute on function public.nexo_posts_get_feed_recommended(integer,integer) to authenticated;
revoke all on function public.nexo_posts_get_feed_scoped_base(integer,integer,text) from public,anon,authenticated;
revoke all on function public.nexo_posts_get_feed_recommended_base(integer,integer) from public,anon,authenticated;

commit;
