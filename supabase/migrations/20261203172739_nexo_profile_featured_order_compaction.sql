-- Keep Featured ordering contiguous after an item is removed.
begin;

create or replace function public.nexo_profile_featured_remove(p_featured_id uuid)
returns boolean
language plpgsql
security definer
set search_path=''
as $$
declare v_owner_id uuid;
begin
  delete from public.profile_featured_items fi
  where fi.id=p_featured_id and fi.owner_id=auth.uid()
  returning fi.owner_id into v_owner_id;
  if v_owner_id is null then return false; end if;

  with ranked as(
    select fi.id,(row_number() over(order by fi.sort_order,fi.created_at,fi.id)-1)::integer as new_order
    from public.profile_featured_items fi where fi.owner_id=v_owner_id
  )
  update public.profile_featured_items fi
  set sort_order=ranked.new_order
  from ranked where ranked.id=fi.id;
  return true;
end;
$$;

commit;
