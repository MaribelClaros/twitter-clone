CREATE TABLE comments (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    tweet_id   UUID        NOT NULL,
    author_id  UUID        NOT NULL,
    content    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    -- Deleting a tweet or a user removes their comments too
    CONSTRAINT comments_tweet_id_fkey FOREIGN KEY (tweet_id) REFERENCES tweets (id) ON DELETE CASCADE,
    CONSTRAINT comments_author_id_fkey FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE CASCADE,
    -- char_length counts code points, the same as the Java validation, so an emoji is one character
    CONSTRAINT comments_content_length CHECK (char_length(content) BETWEEN 1 AND 280)
);

-- Lists a tweet's comments oldest first and counts them
CREATE INDEX comments_tweet_created_at_idx ON comments (tweet_id, created_at, id);

-- Keeps deleting a user from scanning the whole table
CREATE INDEX comments_author_id_idx ON comments (author_id);

-- A comment notifies the tweet's author, once per comment: a second comment is news too, unlike a second like
ALTER TABLE notifications
    ADD COLUMN comment_id UUID,
    ADD CONSTRAINT notifications_comment_id_fkey FOREIGN KEY (comment_id) REFERENCES comments (id) ON DELETE CASCADE,
    DROP CONSTRAINT notifications_type,
    ADD CONSTRAINT notifications_type CHECK (type IN ('follow', 'like', 'comment')),
    DROP CONSTRAINT notifications_tweet_only_for_likes,
    ADD CONSTRAINT notifications_tweet_only_for_likes_and_comments
        CHECK ((type IN ('like', 'comment')) = (tweet_id IS NOT NULL)),
    ADD CONSTRAINT notifications_comment_only_for_comments CHECK ((type = 'comment') = (comment_id IS NOT NULL)),
    DROP CONSTRAINT notifications_once,
    ADD CONSTRAINT notifications_once UNIQUE NULLS NOT DISTINCT (recipient_id, actor_id, type, tweet_id, comment_id);

-- Keeps deleting a comment from scanning the whole table
CREATE INDEX notifications_comment_id_idx ON notifications (comment_id) WHERE comment_id IS NOT NULL;
