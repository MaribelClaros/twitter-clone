# Twitter Clone

Twitter/X clone built for The Flock technical challenge.

Work in progress. The runbook will be added here.

## Technical design

### 1. Architecture

![The client calls the frontend, nginx serves the React build and proxies /api to the Spring Boot backend, which reads and writes PostgreSQL and runs Flyway migrations and the seed at startup](docs/diagrams/architecture.png)

In development the Vite dev server takes the place of nginx and proxies `/api` to the backend.

- Monorepo with `backend/` (Spring Boot), `frontend/` (Vite + React + TypeScript) and `e2e/` (Playwright).
- Backend on Java 21 + Spring Boot, PostgreSQL, Flyway migrations.
- Frontend and backend share the same origin. In development the Vite proxy forwards `/api` to the backend. In Docker an nginx serves the frontend build and proxies `/api`. The session cookie works without CORS.
- Backend packaged by feature (`auth`, `user`, `tweet`, `follow`, `like`, `search`), each with controller, service and repository.
- Layer rules
  - Controllers only receive and return DTOs, never entities.
  - Business logic lives in services.
  - SQL and queries live only in repositories.
- Spring Data JPA for writes and simple reads. List reads (timeline, profile, search) use queries projected to DTOs to avoid N+1.
- Errors as `ProblemDetail` (RFC 9457) from a single `@RestControllerAdvice`.
  - 400 validation, with per-field details
  - 401 no session
  - 403 action on someone else's resource
  - 404 resource not found
  - 409 email or username already taken
- Configuration through environment variables, validated at startup. The app fails fast if something required is missing.

### 2. Data model

IDs are `BIGINT GENERATED ALWAYS AS IDENTITY`. They grow monotonically, which makes them a good tie-breaker for cursor pagination. They are enumerable, which is acceptable because all content is visible to any logged-in user.

**users**
- `id`, `email` (unique, stored lowercase), `username` (unique case-insensitive, `^[A-Za-z0-9_]{3,15}$`), `display_name` (1 to 50), `bio` (up to 160, may be empty), `password_hash`, `created_at`
- The avatar is a placeholder generated in the frontend from the username (initials and color). No column.

**tweets**
- `id`, `author_id` (FK to users, `ON DELETE CASCADE`), `content`, `created_at`
- `CHECK (char_length(content) BETWEEN 1 AND 280)`. `char_length` counts code points in PostgreSQL, the same as the Java validation (`codePointCount`).
- Index on `(author_id, created_at DESC, id DESC)`

**follows**
- `follower_id`, `followee_id`, `created_at`
- PK `(follower_id, followee_id)` and `CHECK (follower_id <> followee_id)`
- Index on `(followee_id)` for the followers list

**likes**
- `user_id`, `tweet_id` (FK with `ON DELETE CASCADE`), `created_at`
- PK `(user_id, tweet_id)`, so a duplicate like is impossible
- Index on `(tweet_id)` for counting

**Like count.** Computed at read time in the same query that loads the page. Not denormalized into `tweets`. At a larger scale a denormalized or cached counter would be the next step.

**Search.** `pg_trgm` extension with GIN indexes on `username` and `display_name`, queried with `ILIKE` escaping `%`, `_` and `\`.

### 3. Timeline

Fan-out on read. The timeline contains tweets from followed users plus the user's own tweets, newest first.

![Sequence of loading the timeline, a first page with a next cursor and a second page that is the last one](docs/diagrams/timeline.png)

```sql
SELECT t.id, t.content, t.created_at,
       u.username, u.display_name,
       (SELECT count(*) FROM likes l WHERE l.tweet_id = t.id)                       AS like_count,
       EXISTS (SELECT 1 FROM likes l WHERE l.tweet_id = t.id AND l.user_id = :me)  AS liked_by_me
FROM tweets t
JOIN users u ON u.id = t.author_id
WHERE (t.author_id = :me
       OR t.author_id IN (SELECT followee_id FROM follows WHERE follower_id = :me))
  AND (:cursorTs IS NULL OR (t.created_at, t.id) < (:cursorTs, :cursorId))
ORDER BY t.created_at DESC, t.id DESC
LIMIT :size + 1
```

- Cursor pagination on `(created_at, id)`, not offset. Fetching `size + 1` rows tells whether there is a next page.
- The cursor is opaque (base64 of `created_at` + `id`). An invalid cursor returns 400.
- Default `size` is 20, maximum 50.
- Profile tweets use the same query shape with `author_id = :userId`.
- Fan-out on write is not needed at this scale. It would add a timeline table, write jobs and the problem of users with many followers. It is documented as a possible evolution.

### 4. Authentication

![Sequence of a login, from getting the CSRF token to using the session cookie on the next request](docs/diagrams/login.png)

- Spring Security with server-side sessions and our own users table. No external providers.
- Passwords hashed with BCrypt. Minimum 8 characters.
- Session cookie `HttpOnly`, `SameSite=Lax`, `Secure` configurable per environment (off in local development).
- JSON login and registration from the SPA, not the default form login. Registering logs the user in.
- Login with email and password. Generic "invalid credentials" error that does not reveal whether the email exists.
- Session id rotated on login (session fixation protection, enabled by default).
- CSRF enabled with `CookieCsrfTokenRepository` (`XSRF-TOKEN` cookie readable by JS). The client sends the `X-XSRF-TOKEN` header on every state-changing request.
- A request to `/api/**` without a session gets a JSON 401, never a redirect.
- Public endpoints are only `POST /api/auth/register`, `POST /api/auth/login` and `GET /api/auth/csrf`. Everything else, profiles included, requires a session.
- Sessions live in the process memory. Running several instances would require Spring Session with JDBC or Redis.

### 5. API

All routes under `/api`. Paginated lists return `{ "items": [...], "nextCursor": "..." | null }`.

**Auth**
- `GET /auth/csrf` → 204, sets the token cookie
- `POST /auth/register` `{ email, username, displayName, password }` → 201 with the user
- `POST /auth/login` `{ email, password }` → 200 with the user
- `POST /auth/logout` → 204
- `GET /auth/me` → 200 with the current user, 401 without a session

**Users**
- `GET /users/{username}` → profile with `followersCount`, `followingCount`, `tweetsCount`, `followedByMe`
- `PATCH /users/me` `{ displayName, bio }` → 200
- `GET /users/{username}/tweets?cursor=`
- `GET /users/{username}/followers?cursor=` and `GET /users/{username}/following?cursor=`
- `PUT /users/{username}/follow` → 204, idempotent. Following yourself → 400.
- `DELETE /users/{username}/follow` → 204, idempotent
- `GET /users/search?q=` → up to 20 results. `q` between 1 and 50 characters.

**Tweets**
- `POST /tweets` `{ content }` → 201 with the tweet
- `DELETE /tweets/{id}` → 204. Someone else's tweet → 403. Not found → 404.
- `GET /timeline?cursor=&size=`
- `PUT /tweets/{id}/like` and `DELETE /tweets/{id}/like` → 200 with `{ likeCount, likedByMe }`, idempotent

**Tweet shape**

```json
{
  "id": 123,
  "content": "hello",
  "createdAt": "2026-12-15T17:05:00Z",
  "author": { "username": "maribel", "displayName": "Maribel" },
  "likeCount": 4,
  "likedByMe": true
}
```

Dates are always UTC (ISO 8601). The frontend displays them in the browser's time zone.

### 6. Frontend

- Vite + React + TypeScript, React Router, TanStack Query (`useInfiniteQuery` for the timeline), Tailwind.
- Forms with react-hook-form + zod, using the same rules as the backend (280 code points, username regex).
- A single HTTP client (`api/client.ts`) with `credentials: "include"`, the CSRF header and 401 handling (redirect to login).
- Organized by feature (`features/auth`, `features/tweets`, `features/users`, `features/timeline`) and `components/ui` for generic pieces.
- Routes
  - `/login`, `/register`
  - `/` timeline with the composer on top
  - `/u/:username` profile with its tweets
  - `/u/:username/followers` and `/u/:username/following`
  - `/search`
  - `/settings/profile`
- Protected routes through a wrapper that queries `/auth/me`.
- Optimistic updates for like and follow, with rollback on error.
- Mobile-first layout
  - mobile (< 640px) with a bottom navigation bar
  - tablet (640 to 1024px) with an icon sidebar
  - desktop (> 1024px) with a full sidebar and a right column with search

### 7. Testing

- **Backend unit** (JUnit 5, Mockito where there is logic). Validations (280 with emojis, username, bio), service rules (no self-follow, delete only your own tweets), cursor encoding.
- **Backend integration** (`@SpringBootTest` + MockMvc + Testcontainers with real PostgreSQL). Every endpoint with its happy path and its errors (401, 403, 404, 409, 400). Timeline ordering, cursor with `created_at` ties, own tweets included, non-followed users excluded.
- **Coverage** with JaCoCo. The build fails below 85%. Only the `main` class is excluded.
- **E2E** (Playwright, in `e2e/`) against the running stack. Register, logout, login with the new user, protected route without a session.
- **Frontend** (Vitest + React Testing Library + MSW). Login flow, create tweet (counter, button disabled over 280, tweet shows up in the timeline), follow and unfollow.

### 8. Seed

- `CommandLineRunner` enabled with `APP_SEED_ENABLED=true`, separate from migrations.
- Idempotent. It does nothing if users already exist.
- Deterministic (DataFaker with a fixed seed).
- 12 users with 5 to 15 tweets each, dates relative to now spread over the last 14 days.
- Each user follows 3 to 7 others, with cross-likes.
- Fixed demo user for the README (`demo@flock.dev`), with its password defined in the seed.

### 9. Configuration

`.env.example` lists every variable with a description and an example value.

- `DB_URL`, `DB_USER`, `DB_PASSWORD`
- `SERVER_PORT`
- `APP_SEED_ENABLED`
- `SESSION_COOKIE_SECURE`

### 10. Bonus

- Docker Compose with PostgreSQL, backend and frontend (nginx), started with a single command.
- A second bonus will be chosen once the core is done (notifications or SSE).
