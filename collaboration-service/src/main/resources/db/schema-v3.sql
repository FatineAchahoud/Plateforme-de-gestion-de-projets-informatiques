BEGIN;
DO $$ BEGIN
 IF current_database() <> 'collaboration_db' OR current_user <> 'collaboration_app' THEN
   RAISE EXCEPTION 'Expected collaboration_app on collaboration_db';
 END IF;
END $$;
ALTER TABLE messages ADD CONSTRAINT uq_message_room_id UNIQUE (conversation_id,id);
ALTER TABLE conversation_participants ADD COLUMN last_read_message_id uuid,
 ADD CONSTRAINT fk_read_position FOREIGN KEY(conversation_id,last_read_message_id) REFERENCES messages(conversation_id,id);
CREATE TABLE notifications (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), recipient_id text NOT NULL,
 type varchar(24) NOT NULL, conversation_id uuid NOT NULL REFERENCES conversations(id),
 message_id uuid, created_at timestamptz NOT NULL DEFAULT clock_timestamp(), read_at timestamptz,
 CHECK ((type='NEW_MESSAGE' AND message_id IS NOT NULL) OR (type='PARTICIPANT_ADDED' AND message_id IS NULL)),
 FOREIGN KEY(conversation_id,message_id) REFERENCES messages(conversation_id,id)
);
CREATE INDEX idx_notification_feed ON notifications(recipient_id,created_at DESC,id DESC);
CREATE INDEX idx_notification_unread ON notifications(recipient_id,conversation_id) WHERE read_at IS NULL;
COMMIT;
