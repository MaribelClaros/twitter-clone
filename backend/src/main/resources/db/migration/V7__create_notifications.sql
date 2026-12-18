CREATE TABLE notifications (
    id           UUID        PRIMARY KEY DEFAULT uuidv7(),
    recipient_id UUID        NOT NULL,
    actor_id     UUID        NOT NULL,
    type         TEXT        NOT NULL,
    tweet_id     UUID,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at      TIMESTAMPTZ,

    CONSTRAINT notifications_recipient_id_fkey FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT notifications_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE CASCADE,
    -- Deleting a tweet also removes the notifications about likes on it
    CONSTRAINT notifications_tweet_id_fkey FOREIGN KEY (tweet_id) REFERENCES tweets (id) ON DELETE CASCADE,
    CONSTRAINT notifications_type CHECK (type IN ('follow', 'like')),
    CONSTRAINT notifications_tweet_only_for_likes CHECK ((type = 'like') = (tweet_id IS NOT NULL)),
    CONSTRAINT notifications_not_self CHECK (recipient_id <> actor_id),
    -- One notification per event. Following or liking again after undoing it never notifies twice, so toggling cannot
    -- be used to flood someone. NULLS NOT DISTINCT makes this hold for follows too, which have no tweet
    CONSTRAINT notifications_once UNIQUE NULLS NOT DISTINCT (recipient_id, actor_id, type, tweet_id)
);

-- Lists a user's notifications newest first
CREATE INDEX notifications_recipient_created_at_idx ON notifications (recipient_id, created_at DESC, id DESC);

-- Counts the unread ones. Partial, so it only holds the few that are unread
CREATE INDEX notifications_unread_idx ON notifications (recipient_id) WHERE read_at IS NULL;

-- Keep deleting a user or a tweet from scanning the whole table
CREATE INDEX notifications_actor_id_idx ON notifications (actor_id);
CREATE INDEX notifications_tweet_id_idx ON notifications (tweet_id) WHERE tweet_id IS NOT NULL;
