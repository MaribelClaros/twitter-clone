package com.twitterclone.search;

import com.twitterclone.user.UserSummary;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Finds users whose username or display name contains a text, projected straight to DTOs in a single query. */
@Repository
class UserSearchRepository {

    // ILIKE '%text%' is answered by the trigram indexes on username and display_name. The best matches come first: the
    // exact username, then usernames and display names that start with the text, then the rest alphabetically.
    private static final String SEARCH = """
            SELECT u.username, u.display_name, u.bio,
                   EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = :viewerId AND f.followee_id = u.id)
                       AS followed_by_me
            FROM users u
            WHERE u.username ILIKE :contains ESCAPE '\\' OR u.display_name ILIKE :contains ESCAPE '\\'
            ORDER BY lower(u.username) = lower(:text) DESC,
                     u.username ILIKE :startsWith ESCAPE '\\' DESC,
                     u.display_name ILIKE :startsWith ESCAPE '\\' DESC,
                     lower(u.username)
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    UserSearchRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Up to {@code limit} users matching the text, case-insensitive, with whether the viewer follows each of them. */
    List<UserSummary> search(String text, UUID viewerId, int limit) {
        String literal = escapeLikeWildcards(text);
        return jdbc.sql(SEARCH)
                .param("text", text)
                .param("contains", "%" + literal + "%")
                .param("startsWith", literal + "%")
                .param("viewerId", viewerId)
                .param("limit", limit)
                .query((rs, rowNum) -> new UserSummary(
                        rs.getString("username"),
                        rs.getString("display_name"),
                        rs.getString("bio"),
                        rs.getBoolean("followed_by_me")))
                .list();
    }

    // Without escaping, % and _ in the text would act as wildcards. _ is common in usernames, so "a_b" would also
    // match "axb", and a text of only % would list every user.
    static String escapeLikeWildcards(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
