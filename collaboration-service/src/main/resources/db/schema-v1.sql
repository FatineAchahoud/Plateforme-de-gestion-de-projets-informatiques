BEGIN;

DO $$
BEGIN
    IF current_database() <> 'collaboration_db'
       OR current_user <> 'collaboration_app' THEN
        RAISE EXCEPTION
            'Connectez-vous à collaboration_db avec collaboration_app.';
END IF;
END;
$$;

CREATE TABLE public.conversations (
                                      id UUID PRIMARY KEY,
                                      type VARCHAR(16) NOT NULL,
                                      title VARCHAR(120),
                                      project_id TEXT,
                                      channel_key VARCHAR(64),
                                      direct_user_a_id TEXT,
                                      direct_user_b_id TEXT,
                                      created_by_user_id TEXT NOT NULL,
                                      created_at TIMESTAMPTZ(6) NOT NULL,
                                      archived_at TIMESTAMPTZ(6),

                                      CONSTRAINT ck_conversation_type
                                          CHECK (type IN ('PROJECT', 'GROUP', 'DIRECT')),

                                      CONSTRAINT ck_conversation_creator
                                          CHECK (created_by_user_id ~ '[^[:space:]]'),

    CONSTRAINT ck_conversation_title
        CHECK (
            (title IS NOT NULL AND title ~ '[^[:space:]]')
            OR (type = 'DIRECT' AND title IS NULL)
        ),

    CONSTRAINT ck_conversation_project_id
        CHECK (
            project_id IS NULL
            OR project_id ~ '[^[:space:]]'
        ),

    CONSTRAINT ck_conversation_channel_key
        CHECK (
            channel_key IS NULL
            OR channel_key ~ '^[a-z0-9][a-z0-9-]{0,63}$'
        ),

    CONSTRAINT ck_conversation_direct_user_a
        CHECK (
            direct_user_a_id IS NULL
            OR direct_user_a_id ~ '[^[:space:]]'
        ),

    CONSTRAINT ck_conversation_direct_user_b
        CHECK (
            direct_user_b_id IS NULL
            OR direct_user_b_id ~ '[^[:space:]]'
        ),

    CONSTRAINT ck_conversation_shape
        CHECK (
            (
                type = 'PROJECT'
                AND project_id IS NOT NULL
                AND channel_key IS NOT NULL
                AND direct_user_a_id IS NULL
                AND direct_user_b_id IS NULL
            )
            OR
            (
                type = 'GROUP'
                AND project_id IS NULL
                AND channel_key IS NULL
                AND direct_user_a_id IS NULL
                AND direct_user_b_id IS NULL
            )
            OR
            (
                type = 'DIRECT'
                AND project_id IS NULL
                AND channel_key IS NULL
                AND direct_user_a_id IS NOT NULL
                AND direct_user_b_id IS NOT NULL
                AND direct_user_a_id <> direct_user_b_id
                AND created_by_user_id IN (
                    direct_user_a_id,
                    direct_user_b_id
                )
            )
        ),

    CONSTRAINT ck_conversation_archive_date
        CHECK (
            archived_at IS NULL
            OR archived_at >= created_at
        )
);

-- Plusieurs canaux par projet mais une seule clé par projet
CREATE UNIQUE INDEX uq_project_channel
    ON public.conversations (project_id, channel_key)
    WHERE type = 'PROJECT';

-- A/B et B/A représentent la même conversation DIRECT
CREATE UNIQUE INDEX uq_direct_pair
    ON public.conversations (
                             LEAST(direct_user_a_id, direct_user_b_id),
                             GREATEST(direct_user_a_id, direct_user_b_id)
        )
    WHERE type = 'DIRECT';

CREATE TABLE public.conversation_participants (
                                                  id UUID PRIMARY KEY,
                                                  conversation_id UUID NOT NULL,
                                                  user_id TEXT NOT NULL,
                                                  joined_at TIMESTAMPTZ(6) NOT NULL,
                                                  left_at TIMESTAMPTZ(6),

                                                  CONSTRAINT fk_participant_conversation
                                                      FOREIGN KEY (conversation_id)
                                                          REFERENCES public.conversations (id)
                                                          ON DELETE RESTRICT,

                                                  CONSTRAINT uq_participant_user
                                                      UNIQUE (conversation_id, user_id),

                                                  CONSTRAINT ck_participant_user
                                                      CHECK (user_id ~ '[^[:space:]]'),

    CONSTRAINT ck_participant_dates
        CHECK (
            left_at IS NULL
            OR left_at >= joined_at
        )
);

CREATE INDEX idx_participant_user
    ON public.conversation_participants (
                                         user_id,
                                         conversation_id
        );

CREATE TABLE public.messages (
                                 id UUID PRIMARY KEY,
                                 conversation_id UUID NOT NULL,
                                 sender_user_id TEXT NOT NULL,
                                 content TEXT NOT NULL,
                                 sent_at TIMESTAMPTZ(6) NOT NULL,

                                 CONSTRAINT fk_message_conversation
                                     FOREIGN KEY (conversation_id)
                                         REFERENCES public.conversations (id)
                                         ON DELETE RESTRICT,

                                 CONSTRAINT fk_message_author
                                     FOREIGN KEY (conversation_id, sender_user_id)
                                         REFERENCES public.conversation_participants (
                                                                                      conversation_id,
                                                                                      user_id
                                             )
                                         ON DELETE RESTRICT,

                                 CONSTRAINT ck_message_content
                                     CHECK (
                                         char_length(content) BETWEEN 1 AND 4000
                                             AND content ~ '[^[:space:]]'
)
    );

CREATE INDEX idx_message_history
    ON public.messages (
                        conversation_id,
                        sent_at,
                        id
        );

CREATE INDEX idx_message_author
    ON public.messages (
                        conversation_id,
                        sender_user_id
        );

COMMIT;