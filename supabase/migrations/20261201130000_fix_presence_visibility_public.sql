-- Correct the stored privacy enum used by the presence visibility gate.
-- Privacy settings persist 'public' / 'friends' / 'nobody'.
create or replace function public.nexo_presence_can_view(
    p_target_user_id uuid,
    p_visibility_type text
)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_visibility text;
begin
    if auth.uid() is null
       or p_target_user_id is null
       or p_visibility_type not in ('online', 'last_active')
    then
        return false;
    end if;

    if auth.uid() = p_target_user_id then
        return true;
    end if;

    select case
        when p_visibility_type = 'online'
            then pp.online_status_visibility
        else pp.last_active_visibility
    end
    into v_visibility
    from public.profile_privacy pp
    where pp.user_id = p_target_user_id;

    if not found then
        return false;
    end if;

    if v_visibility = 'public' then
        return true;
    end if;

    if v_visibility = 'friends' then
        return exists (
            select 1
            from public.friendships f
            where (
                f.user_one_id = auth.uid()
                and f.user_two_id = p_target_user_id
            )
            or (
                f.user_two_id = auth.uid()
                and f.user_one_id = p_target_user_id
            )
        );
    end if;

    return false;
end;
$function$;

revoke all on function public.nexo_presence_can_view(uuid, text) from public, anon;
grant execute on function public.nexo_presence_can_view(uuid, text) to authenticated;
