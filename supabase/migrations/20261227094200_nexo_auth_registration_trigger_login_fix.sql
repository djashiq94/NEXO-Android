-- Prevent ordinary Supabase Auth updates from being blocked by registration metadata validation.
-- Existing migrations are immutable; this is an additive trigger-function fix.

begin;

create or replace function public.nexo_store_registration_metadata()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    metadata jsonb;
    dob_text text;
    dob_value date;
    mobile_value text;
    terms_value text;
    privacy_value text;
begin
    -- Auth updates such as password login/refresh can update last_sign_in
    -- without changing verification state or registration metadata.
    -- Never block those Auth operations on registration-field validation.
    if tg_op = 'UPDATE'
       and new.email_confirmed_at is not distinct from old.email_confirmed_at
       and new.phone_confirmed_at is not distinct from old.phone_confirmed_at
       and new.raw_user_meta_data is not distinct from old.raw_user_meta_data then
        return new;
    end if;

    -- Only process verified accounts.
    if new.email_confirmed_at is null
       and new.phone_confirmed_at is null then
        return new;
    end if;

    -- The profile must already have been created
    -- by the existing NEXO verification trigger.
    if not exists (
        select 1
        from public.profiles
        where id = new.id
    ) then
        return new;
    end if;

    metadata := coalesce(new.raw_user_meta_data, '{}'::jsonb);

    dob_text := metadata ->> 'date_of_birth';
    mobile_value := metadata ->> 'mobile';
    terms_value := metadata ->> 'terms_version';
    privacy_value := metadata ->> 'privacy_version';

    -- Validate date of birth.
    if dob_text is null
       or dob_text !~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$' then
        raise exception 'Valid date of birth is required';
    end if;

    dob_value := dob_text::date;

    if dob_value > current_date
       or extract(year from age(current_date, dob_value)) < 13
       or extract(year from age(current_date, dob_value)) > 120 then
        raise exception 'Date of birth does not meet NEXO age requirements';
    end if;

    -- Validate international mobile number.
    if mobile_value is null
       or mobile_value !~ '^\\+[1-9][0-9]{7,14}$' then
        raise exception 'Valid international mobile number is required';
    end if;

    -- Require recorded consent.
    if metadata ->> 'terms_accepted' <> 'true'
       or terms_value is null
       or privacy_value is null then
        raise exception 'NEXO Terms and Privacy acceptance is required';
    end if;

    -- Save private registration details.
    insert into public.member_private (
        user_id,
        date_of_birth,
        mobile_number
    )
    values (
        new.id,
        dob_value,
        mobile_value
    )
    on conflict (user_id)
    do update set
        date_of_birth = excluded.date_of_birth,
        mobile_number = excluded.mobile_number;

    -- Record the accepted policy versions.
    insert into public.member_consents (
        user_id,
        terms_version,
        privacy_version
    )
    values (
        new.id,
        terms_value,
        privacy_value
    )
    on conflict (
        user_id,
        terms_version,
        privacy_version
    )
    do nothing;

    return new;
end;
$function$;

commit;