package com.twitterclone.search;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class SearchService {

    static final int MAX_RESULTS = 20;

    private final UserSearchRepository userSearchRepository;

    SearchService(UserSearchRepository userSearchRepository) {
        this.userSearchRepository = userSearchRepository;
    }

    /** Users matching the text, ignoring surrounding whitespace, best matches first. */
    @Transactional(readOnly = true)
    UserSearchResponse searchUsers(UUID viewerId, String text) {
        return new UserSearchResponse(userSearchRepository.search(text.strip(), viewerId, MAX_RESULTS));
    }
}
