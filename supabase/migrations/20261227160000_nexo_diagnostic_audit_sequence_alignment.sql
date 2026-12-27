-- Align the diagnostic audit identity sequence after importing existing audit rows.
-- Without this, profile UPDATE triggers can fail with duplicate primary-key violations.
DO $$
DECLARE
    v_sequence text;
    v_max_id bigint;
BEGIN
    IF to_regclass('public.nexo_diagnostic_audit') IS NULL THEN
        RETURN;
    END IF;

    v_sequence := pg_get_serial_sequence(
        'public.nexo_diagnostic_audit',
        'id'
    );

    IF v_sequence IS NULL THEN
        RETURN;
    END IF;

    SELECT coalesce(max(id), 1)
      INTO v_max_id
      FROM public.nexo_diagnostic_audit;

    PERFORM setval(v_sequence::regclass, greatest(v_max_id, 1), true);
END
$$;
