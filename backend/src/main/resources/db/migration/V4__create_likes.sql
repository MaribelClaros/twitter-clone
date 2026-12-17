CREATE TABLE likes (
    user_id    UUID        NOT NULL,
    tweet_id   UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    -- Also serves "has this user liked this tweet", since user_id leads the key
    CONSTRAINT likes_pkey PRIMARY KEY (user_id, tweet_id),
    CONSTRAINT likes_user_id_fkey FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT likes_tweet_id_fkey FOREIGN KEY (tweet_id) REFERENCES tweets (id) ON DELETE CASCADE
);

-- Counts the likes of a tweet, and keeps deleting a tweet from scanning the whole table
CREATE INDEX likes_tweet_id_idx ON likes (tweet_id);
