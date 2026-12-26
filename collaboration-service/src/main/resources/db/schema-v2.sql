-- Run once after schema-v1.sql. Preserves the manager of every existing group.
BEGIN;
DO $$
BEGIN
    IF current_database() <> 'collaboration_db' OR current_user <> 'collaboration_app' THEN
        RAISE EXCEPTION 'Expected collaboration_app on collaboration_db';
    END IF;
END;
$$;
ALTER TABLE public.conversations ADD COLUMN group_manager_user_id TEXT;
UPDATE public.conversations SET group_manager_user_id = created_by_user_id WHERE type = 'GROUP';
ALTER TABLE public.conversations ADD CONSTRAINT ck_group_manager CHECK (
    (type = 'GROUP' AND group_manager_user_id IS NOT NULL AND group_manager_user_id ~ '[^[:space:]]')
    OR (type <> 'GROUP' AND group_manager_user_id IS NULL)
);
COMMIT;
