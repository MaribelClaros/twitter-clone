package com.twitterclone.search;

import com.twitterclone.auth.AuthenticatedUser;
import com.twitterclone.common.validation.CodePointLength;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Under /api/search instead of /api/users/search, which would collide with the profile of a user named "search"
@RestController
@RequestMapping("/api/search")
class SearchController {

    private final SearchService searchService;

    SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/users")
    UserSearchResponse searchUsers(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam @NotBlank @CodePointLength(max = 50, message = "must be at most 50 characters") String q) {
        return searchService.searchUsers(user.id(), q);
    }
}
