-- Trigram indexes let ILIKE '%text%' find users without reading the whole table. pg_trgm is a trusted extension, so the
-- database owner can create it without being a superuser.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX users_username_trgm_idx ON users USING gin (username gin_trgm_ops);
CREATE INDEX users_display_name_trgm_idx ON users USING gin (display_name gin_trgm_ops);
