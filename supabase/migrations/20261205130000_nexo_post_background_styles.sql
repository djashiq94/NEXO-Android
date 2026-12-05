-- Add privacy-filtered background styles for short text-only posts.
begin;

create table if not exists public.post_background_styles (
    post_id uuid primary key references public.posts(id) on delete cascade,
    background_style text not null
        check (background_style in ('sunset', 'ocean', 'violet', 'mint', 'rose', 'midnight')),
    created_at timestamptz not null default now()
);

alter table public.post_background_styles enable row level security;
revoke all on table public.post_background_styles from public, anon, authenticated;

create or replace function public.nexo_posts_create_with_background(
    p_content text,
    p_visibility text,
    p_background_style text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_post_id uuid;
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_content is null or pg_catalog.char_length(pg_catalog.btrim(p_content)) not between 1 and 280 then
        raise exception 'Background posts must contain between 1 and 280 characters' using errcode = '22023';
    end if;
    if p_background_style is null or p_background_style not in (
        'sunset', 'ocean', 'violet', 'mint', 'rose', 'midnight'
    ) then
        raise exception 'Choose a valid post background' using errcode = '22023';
    end if;

    v_post_id := public.nexo_posts_create(p_content, p_visibility);

    insert into public.post_background_styles(post_id, background_style)
    values (v_post_id, p_background_style);

    return v_post_id;
end;
$function$;

create or replace function public.nexo_posts_get_background_styles(
    p_post_ids uuid[]
)
returns table(
    post_id uuid,
    background_style text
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
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_post_ids is null or pg_catalog.cardinality(p_post_ids) = 0 then
        return;
    end if;
    if pg_catalog.cardinality(p_post_ids) > 50 then
        raise exception 'Too many post IDs requested' using errcode = '22023';
    end if;

    return query
    select styles.post_id, styles.background_style
    from public.post_background_styles styles
    join public.posts p on p.id = styles.post_id
    where p.id = any(p_post_ids)
      and p.status = 'active'
      and p.deleted_at is null
      and public.nexo_posts_can_view_post(p.id);
end;
$function$;

revoke all on function public.nexo_posts_create_with_background(text, text, text) from public, anon;
grant execute on function public.nexo_posts_create_with_background(text, text, text) to authenticated;

revoke all on function public.nexo_posts_get_background_styles(uuid[]) from public, anon;
grant execute on function public.nexo_posts_get_background_styles(uuid[]) to authenticated;

comment on table public.post_background_styles is
    'Optional presentation metadata for short text-only posts. Access is mediated by authenticated RPCs that re-check post visibility.';

commit;