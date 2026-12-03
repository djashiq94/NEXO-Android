begin;
create or replace function public.nexo_posts_get_feed_favorites(
 p_limit integer default 30,p_offset integer default 0
)
returns table(
 post_id uuid,author_id uuid,author_name text,username text,profile_photo_url text,
 content text,visibility text,created_at timestamptz,reaction_count bigint,comment_count bigint,
 viewer_reaction text,shared_post_id uuid,shared_author_name text,shared_content text,shared_created_at timestamptz
)
language plpgsql stable security definer set search_path=''
as $$
declare v_viewer uuid:=auth.uid();
begin
 if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_limit is null or p_limit not between 1 and 50 or p_offset is null or p_offset not between 0 and 10000 then
   raise exception 'Invalid feed page' using errcode='22023';
 end if;
 if not exists(select 1 from public.profiles where id=v_viewer and account_status='active') then
   raise exception 'Active profile required' using errcode='42501';
 end if;
 return query
 select
   p.id,p.author_id,
   case when p.author_id=v_viewer or coalesce(pp.allow_name_discovery,false)
     then pg_catalog.btrim(coalesce(pr.first_name,'')||' '||coalesce(pr.last_name,''))
     else 'NEXO member' end,
   case when p.author_id=v_viewer or coalesce(pp.allow_username_discovery,false)
     then pr.username::text else null::text end,
   case when p.author_id=v_viewer or pp.profile_visibility='public'
      or (pp.profile_visibility='friends' and exists(select 1 from public.friendships f where
        (f.user_one_id=v_viewer and f.user_two_id=p.author_id) or
        (f.user_one_id=p.author_id and f.user_two_id=v_viewer)))
     then pr.profile_photo_url::text else null::text end,
   p.content,p.visibility,p.created_at,
   (select count(*) from public.post_reactions r where r.post_id=p.id),
   (select count(*) from public.post_comments c where c.post_id=p.id and c.status='active'),
   (select r.reaction from public.post_reactions r where r.post_id=p.id and r.user_id=v_viewer limit 1),
   p.shared_post_id,
   case when original.id is null then null
     when original.author_id=v_viewer or coalesce(original_priv.allow_name_discovery,false)
     then pg_catalog.btrim(coalesce(original_author.first_name,'')||' '||coalesce(original_author.last_name,''))
     else 'NEXO member' end,
   case when original.id is not null then original.content else null end,
   case when original.id is not null then original.created_at else null end
 from public.posts p
 join public.feed_member_favorites fav on fav.viewer_id=v_viewer and fav.member_id=p.author_id
 join public.profiles pr on pr.id=p.author_id and pr.account_status='active'
 left join public.profile_privacy pp on pp.user_id=pr.id
 left join public.posts original on original.id=p.shared_post_id
   and original.status='active' and original.deleted_at is null
   and public.nexo_posts_can_view_post(original.id)
 left join public.profiles original_author on original_author.id=original.author_id
 left join public.profile_privacy original_priv on original_priv.user_id=original_author.id
 where p.status='active' and p.deleted_at is null
   and public.nexo_posts_can_view_post(p.id)
   and not exists(select 1 from public.user_blocks b where
     (b.blocker_id=v_viewer and b.blocked_id=p.author_id) or
     (b.blocker_id=p.author_id and b.blocked_id=v_viewer))
   and not exists(select 1 from public.feed_post_feedback fb where
     fb.viewer_id=v_viewer and fb.post_id=p.id and fb.action='hide')
   and not exists(select 1 from public.feed_member_snoozes s where
     s.viewer_id=v_viewer and s.member_id=p.author_id and s.snoozed_until>pg_catalog.now())
 order by p.created_at desc,p.id desc
 limit p_limit offset p_offset;
end $$;
revoke all on function public.nexo_posts_get_feed_favorites(integer,integer) from public,anon;
grant execute on function public.nexo_posts_get_feed_favorites(integer,integer) to authenticated;
commit;