package com.twitterclone.search;

import com.twitterclone.user.UserSummary;
import java.util.List;

/**
 * The best matches of a user search, at most {@link SearchService#MAX_RESULTS}. Wrapped in an object instead of a bare
 * array so pagination or a total can be added later without breaking clients.
 */
public record UserSearchResponse(List<UserSummary> items) {}
