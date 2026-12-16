CREATE TABLE tweets (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    author_id  UUID        NOT NULL,
    content    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT tweets_author_id_fkey FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT tweets_content_length CHECK (char_length(content) BETWEEN 1 AND 280)
);

-- Lists an author's tweets newest first, and keeps deleting a user from scanning the whole table
CREATE INDEX tweets_author_created_at_idx ON tweets (author_id, created_at DESC, id DESC);
