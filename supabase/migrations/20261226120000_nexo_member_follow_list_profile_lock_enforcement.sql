-- Forward-only profile-lock enforcement for member follower/following lists.
-- Preserve the public RPC signature, return contract, audience rules and ACLs.
-- Apply only after authoritative baseline reconciliation and disposable replay.
DO $migration$
DECLARE
    v_definition text;
    v_old text := '    IF NOT FOUND THEN
        RAISE EXCEPTION ''Member follow list is unavailable.'';
    END IF;

    IF EXISTS (';
    v_new text := '    IF NOT FOUND THEN
        RAISE EXCEPTION ''Member follow list is unavailable.'';
    END IF;

    IF public.nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id) THEN
        RAISE EXCEPTION ''Member follow list is unavailable.'';
    END IF;

    IF EXISTS (';
BEGIN
    v_definition := pg_catalog.pg_get_functiondef(
        'public.nexo_get_member_follow_list(uuid,text,integer,integer)'::pg_catalog.regprocedure
    );

    IF pg_catalog.position(v_new IN v_definition) > 0 THEN
        RAISE NOTICE 'Member follow-list profile-lock gate is already present.';
        RETURN;
    END IF;

    IF pg_catalog.position(v_old IN v_definition) = 0 THEN
        RAISE EXCEPTION 'Could not locate expected active-target guard in nexo_get_member_follow_list';
    END IF;

    v_definition := pg_catalog.replace(v_definition, v_old, v_new);
    EXECUTE v_definition;
END;
$migration$;
