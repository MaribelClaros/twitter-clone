package com.twitterclone.profile;

import com.twitterclone.common.error.ForbiddenException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProfileService {

    private final UserRepository userRepository;
    private final ProfileQueryRepository profileQueryRepository;

    ProfileService(UserRepository userRepository, ProfileQueryRepository profileQueryRepository) {
        this.userRepository = userRepository;
        this.profileQueryRepository = profileQueryRepository;
    }

    /** The profile as seen by the viewer. Fails if the user does not exist. */
    @Transactional(readOnly = true)
    ProfileResponse get(UUID viewerId, String username) {
        return profileQueryRepository.findByUsername(username, viewerId).orElseThrow(ProfileService::userNotFound);
    }

    /** Applies the fields present in the request. Fails if the user does not exist or is not the editor. */
    @Transactional
    ProfileResponse update(UUID editorId, String username, UpdateProfileRequest request) {
        User user = userRepository.findByUsername(username).orElseThrow(ProfileService::userNotFound);
        if (!user.getId().equals(editorId)) {
            throw new ForbiddenException("You can only edit your own profile.");
        }
        if (request.displayName() != null) {
            user.changeDisplayName(request.displayName());
        }
        if (request.bio() != null) {
            user.changeBio(request.bio());
        }
        // The profile is read with plain SQL, which does not see changes JPA has not written yet
        userRepository.flush();
        return get(editorId, user.getUsername());
    }

    private static NotFoundException userNotFound() {
        return new NotFoundException("User not found.");
    }
}
