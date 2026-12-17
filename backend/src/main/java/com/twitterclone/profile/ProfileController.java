package com.twitterclone.profile;

import com.twitterclone.auth.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/{username}")
class ProfileController {

    private final ProfileService profileService;

    ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    ProfileResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
        return profileService.get(user.id(), username);
    }

    @PatchMapping
    ProfileResponse update(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String username,
            @Valid @RequestBody UpdateProfileRequest body) {
        return profileService.update(user.id(), username, body);
    }
}
