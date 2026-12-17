-- The followers and following lists are ordered newest follow first and paginated by (created_at, user id). These
-- indexes return each list already in that order, so a page reads only its own rows instead of sorting every follow
-- of the user.

-- Replaces follows_followee_id_idx. followee_id still leads, so it keeps serving the followers count and the cascade
-- when a user is deleted.
DROP INDEX follows_followee_id_idx;
CREATE INDEX follows_followee_created_at_idx ON follows (followee_id, created_at DESC, follower_id DESC);

-- The primary key keeps serving the timeline and the follow lookups, it only lacks the order
CREATE INDEX follows_follower_created_at_idx ON follows (follower_id, created_at DESC, followee_id DESC);
