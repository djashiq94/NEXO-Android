-- Avoid PL/pgSQL OUT-parameter name ambiguity in the Featured RPC ordering.
begin;

create or replace function public.nexo_profile_featured_list(p_member_user_id uuid)
returns table(
  featured_id uuid,item_type text,source_id uuid,title text,summary text,
  media_bucket text,media_path text,file_name text,mime_type text,
  source_post_id uuid,source_album_id uuid,source_attachment_id uuid,sort_order integer
)
language plpgsql stable security definer set search_path=''
as $$
declare
  v_viewer_id uuid:=auth.uid();
  v_profile_visibility text;
  v_is_friend boolean:=false;
begin
  if v_viewer_id is null or p_member_user_id is null then return; end if;
  select pp.profile_visibility into v_profile_visibility
  from public.profiles pr join public.profile_privacy pp on pp.user_id=pr.id
  where pr.id=p_member_user_id and pr.account_status='active';
  if not found then return; end if;

  if v_viewer_id<>p_member_user_id then
    if exists(
      select 1 from public.user_blocks b
      where (b.blocker_id=v_viewer_id and b.blocked_id=p_member_user_id)
         or (b.blocker_id=p_member_user_id and b.blocked_id=v_viewer_id)
    ) then return; end if;
    select exists(
      select 1 from public.friendships f
      where (f.user_one_id=v_viewer_id and f.user_two_id=p_member_user_id)
         or (f.user_one_id=p_member_user_id and f.user_two_id=v_viewer_id)
    ) into v_is_friend;
    if not (v_profile_visibility='public' or (v_profile_visibility='friends' and v_is_friend)) then
      return;
    end if;
  end if;

  return query
  select fi.id,'post'::text,p.id,'Post'::text,left(p.content,240),
         null::text,null::text,null::text,null::text,
         p.id,null::uuid,null::uuid,fi.sort_order
  from public.profile_featured_items fi
  join public.posts p on p.id=fi.post_id
  where fi.owner_id=p_member_user_id and fi.item_type='post'
    and p.author_id=p_member_user_id and public.nexo_posts_can_view_post(p.id)

  union all

  select fi.id,'album'::text,a.id,a.title,a.description,
         cover.storage_bucket,cover.storage_path,cover.file_name,cover.mime_type,
         null::uuid,a.id,null::uuid,fi.sort_order
  from public.profile_featured_items fi
  join public.profile_photo_albums a on a.id=fi.album_id
  left join public.profile_photo_album_items cover
    on cover.id=coalesce(a.cover_item_id,(
      select i.id from public.profile_photo_album_items i
      where i.album_id=a.id order by i.sort_order,i.created_at limit 1
    ))
  where fi.owner_id=p_member_user_id and fi.item_type='album'
    and a.owner_id=p_member_user_id
    and public.nexo_profile_albums_can_view_album(a.id)

  union all

  select fi.id,'photo'::text,pa.id,pa.file_name,left(p.content,240),
         pa.storage_bucket,pa.storage_path,pa.file_name,pa.mime_type,
         p.id,null::uuid,pa.id,fi.sort_order
  from public.profile_featured_items fi
  join public.post_attachments pa on pa.id=fi.attachment_id
  join public.posts p on p.id=pa.post_id
  where fi.owner_id=p_member_user_id and fi.item_type='photo'
    and pa.author_id=p_member_user_id and pa.media_type='image'
    and public.nexo_posts_can_view_post(p.id)
  order by 13,1;
end;
$$;

create or replace function public.nexo_profile_featured_candidates(p_owner_id uuid)
returns table(
  item_type text,source_id uuid,title text,summary text,
  media_bucket text,media_path text,file_name text,mime_type text,
  source_post_id uuid,source_album_id uuid,source_attachment_id uuid,created_at timestamptz
)
language plpgsql stable security definer set search_path=''
as $$
declare v_user_id uuid:=auth.uid();
begin
  if v_user_id is null or p_owner_id is distinct from v_user_id then
    raise exception 'Only your own profile can manage Featured items' using errcode='42501';
  end if;
  if not exists(select 1 from public.profiles p where p.id=v_user_id and p.account_status='active') then
    raise exception 'Active account required' using errcode='42501';
  end if;

  return query
  select 'post'::text,p.id,'Post'::text,left(p.content,240),
         null::text,null::text,null::text,null::text,
         p.id,null::uuid,null::uuid,p.created_at
  from public.posts p
  where p.author_id=v_user_id and p.status='active' and p.deleted_at is null
    and not exists(select 1 from public.profile_featured_items fi where fi.owner_id=v_user_id and fi.post_id=p.id)

  union all

  select 'album'::text,a.id,a.title,a.description,
         cover.storage_bucket,cover.storage_path,cover.file_name,cover.mime_type,
         null::uuid,a.id,null::uuid,a.created_at
  from public.profile_photo_albums a
  left join public.profile_photo_album_items cover
    on cover.id=coalesce(a.cover_item_id,(
      select i.id from public.profile_photo_album_items i
      where i.album_id=a.id order by i.sort_order,i.created_at limit 1
    ))
  where a.owner_id=v_user_id
    and not exists(select 1 from public.profile_featured_items fi where fi.owner_id=v_user_id and fi.album_id=a.id)

  union all

  select 'photo'::text,pa.id,pa.file_name,left(p.content,240),
         pa.storage_bucket,pa.storage_path,pa.file_name,pa.mime_type,
         p.id,null::uuid,pa.id,pa.created_at
  from public.post_attachments pa
  join public.posts p on p.id=pa.post_id
  where pa.author_id=v_user_id and pa.media_type='image'
    and p.status='active' and p.deleted_at is null
    and not exists(select 1 from public.profile_featured_items fi where fi.owner_id=v_user_id and fi.attachment_id=pa.id)
  order by 12 desc,2
  limit 300;
end;
$$;


commit;
