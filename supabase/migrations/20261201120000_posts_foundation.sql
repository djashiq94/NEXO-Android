-- NEXO posts foundation: text posts, visibility, reactions and comments.
-- All user-facing access is through authenticated RPCs; tables remain RLS-protected.
begin;
create table if not exists public.posts (
 id uuid primary key default gen_random_uuid(),
 author_id uuid not null references auth.users(id) on delete cascade,
 content text not null,
 visibility text not null default 'friends' check (visibility in ('public','friends','followers','only_me')),
 status text not null default 'active' check (status in ('active','hidden','deleted')),
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now(),
 deleted_at timestamptz,
 constraint posts_content_length check (char_length(btrim(content)) between 1 and 5000)
);
create index if not exists posts_feed_created_idx on public.posts(created_at desc) where status='active' and deleted_at is null;
create index if not exists posts_author_created_idx on public.posts(author_id,created_at desc);
create table if not exists public.post_reactions (
 id uuid primary key default gen_random_uuid(),
 post_id uuid not null references public.posts(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,
 reaction text not null default 'like' check (reaction in ('like','love','care','haha','wow','sad','angry')),
 created_at timestamptz not null default now(),
 unique(post_id,user_id)
);
create index if not exists post_reactions_post_idx on public.post_reactions(post_id);
create table if not exists public.post_comments (
 id uuid primary key default gen_random_uuid(),
 post_id uuid not null references public.posts(id) on delete cascade,
 author_id uuid not null references auth.users(id) on delete cascade,
 body text not null,
 status text not null default 'active' check (status in ('active','hidden','deleted')),
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now(),
 constraint post_comments_body_length check (char_length(btrim(body)) between 1 and 2000)
);
create index if not exists post_comments_post_created_idx on public.post_comments(post_id,created_at asc) where status='active';
alter table public.posts enable row level security;
alter table public.post_reactions enable row level security;
alter table public.post_comments enable row level security;
revoke all on public.posts,public.post_reactions,public.post_comments from anon,authenticated;

create or replace function public.nexo_posts_create(p_content text,p_visibility text default 'friends')
returns uuid language plpgsql security definer set search_path='' as $$
declare v_user_id uuid:=auth.uid(); v_post_id uuid;
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 if p_content is null or char_length(btrim(p_content)) not between 1 and 5000 then raise exception 'Post text must be between 1 and 5000 characters'; end if;
 if p_visibility not in ('public','friends','followers','only_me') then raise exception 'Invalid post visibility'; end if;
 insert into public.posts(author_id,content,visibility) values(v_user_id,btrim(p_content),p_visibility) returning id into v_post_id;
 return v_post_id;
end; $$;

create or replace function public.nexo_posts_get_feed(p_limit integer default 30,p_offset integer default 0)
returns table(post_id uuid,author_id uuid,author_name text,username text,profile_photo_url text,content text,visibility text,created_at timestamptz,reaction_count bigint,comment_count bigint,viewer_reaction text)
language sql stable security definer set search_path='' as $$
 select p.id,p.author_id,btrim(coalesce(pr.first_name,'')||' '||coalesce(pr.last_name,'')),pr.username::text,pr.profile_photo_url,p.content,p.visibility,p.created_at,
  (select count(*) from public.post_reactions r where r.post_id=p.id),
  (select count(*) from public.post_comments c where c.post_id=p.id and c.status='active'),
  (select r.reaction from public.post_reactions r where r.post_id=p.id and r.user_id=auth.uid())
 from public.posts p join public.profiles pr on pr.id=p.author_id
 where auth.uid() is not null and p.status='active' and p.deleted_at is null
 and (p.author_id=auth.uid() or p.visibility='public'
  or (p.visibility='friends' and exists(select 1 from public.friendships f where (f.user_one_id=auth.uid() and f.user_two_id=p.author_id) or (f.user_two_id=auth.uid() and f.user_one_id=p.author_id)))
  or (p.visibility='followers' and exists(select 1 from public.user_follows uf where uf.follower_id=auth.uid() and uf.following_id=p.author_id)))
 order by p.created_at desc,p.id desc limit greatest(1,least(coalesce(p_limit,30),50)) offset greatest(coalesce(p_offset,0),0);
$$;

create or replace function public.nexo_posts_toggle_reaction(p_post_id uuid,p_reaction text default 'like')
returns table(reacted boolean,reaction_count bigint)
language plpgsql security definer set search_path='' as $$
declare v_user_id uuid:=auth.uid(); v_existing text;
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 if p_reaction not in ('like','love','care','haha','wow','sad','angry') then raise exception 'Invalid reaction'; end if;
 if not exists(select 1 from public.posts p where p.id=p_post_id and p.status='active' and p.deleted_at is null and
  (p.author_id=v_user_id or p.visibility='public'
   or (p.visibility='friends' and exists(select 1 from public.friendships f where (f.user_one_id=v_user_id and f.user_two_id=p.author_id) or (f.user_two_id=v_user_id and f.user_one_id=p.author_id)))
   or (p.visibility='followers' and exists(select 1 from public.user_follows uf where uf.follower_id=v_user_id and uf.following_id=p.author_id))))
 then raise exception 'Post unavailable'; end if;
 select r.reaction into v_existing from public.post_reactions r where r.post_id=p_post_id and r.user_id=v_user_id;
 if v_existing is null then insert into public.post_reactions(post_id,user_id,reaction) values(p_post_id,v_user_id,p_reaction); reacted:=true;
 elsif v_existing=p_reaction then delete from public.post_reactions where post_id=p_post_id and user_id=v_user_id; reacted:=false;
 else update public.post_reactions set reaction=p_reaction where post_id=p_post_id and user_id=v_user_id; reacted:=true; end if;
 select count(*) into reaction_count from public.post_reactions where post_id=p_post_id;
 return next;
end; $$;

create or replace function public.nexo_posts_add_comment(p_post_id uuid,p_body text)
returns uuid language plpgsql security definer set search_path='' as $$
declare v_user_id uuid:=auth.uid(); v_comment_id uuid;
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 if p_body is null or char_length(btrim(p_body)) not between 1 and 2000 then raise exception 'Comment must be between 1 and 2000 characters'; end if;
 if not exists(select 1 from public.posts p where p.id=p_post_id and p.status='active' and p.deleted_at is null and
  (p.author_id=v_user_id or p.visibility='public'
   or (p.visibility='friends' and exists(select 1 from public.friendships f where (f.user_one_id=v_user_id and f.user_two_id=p.author_id) or (f.user_two_id=v_user_id and f.user_one_id=p.author_id)))
   or (p.visibility='followers' and exists(select 1 from public.user_follows uf where uf.follower_id=v_user_id and uf.following_id=p.author_id))))
 then raise exception 'Post unavailable'; end if;
 insert into public.post_comments(post_id,author_id,body) values(p_post_id,v_user_id,btrim(p_body)) returning id into v_comment_id;
 return v_comment_id;
end; $$;

create or replace function public.nexo_posts_delete(p_post_id uuid)
returns boolean language plpgsql security definer set search_path='' as $$
begin
 update public.posts set status='deleted',deleted_at=now(),updated_at=now()
 where id=p_post_id and author_id=auth.uid() and status='active' and deleted_at is null;
 return found;
end; $$;

revoke all on function public.nexo_posts_create(text,text) from public,anon;
revoke all on function public.nexo_posts_get_feed(integer,integer) from public,anon;
revoke all on function public.nexo_posts_toggle_reaction(uuid,text) from public,anon;
revoke all on function public.nexo_posts_add_comment(uuid,text) from public,anon;
revoke all on function public.nexo_posts_delete(uuid) from public,anon;
grant execute on function public.nexo_posts_create(text,text) to authenticated;
grant execute on function public.nexo_posts_get_feed(integer,integer) to authenticated;
grant execute on function public.nexo_posts_toggle_reaction(uuid,text) to authenticated;
grant execute on function public.nexo_posts_add_comment(uuid,text) to authenticated;
grant execute on function public.nexo_posts_delete(uuid) to authenticated;
commit;
