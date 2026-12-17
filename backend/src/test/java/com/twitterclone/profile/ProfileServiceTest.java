package com.twitterclone.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.twitterclone.common.error.ForbiddenException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    private static final UUID ANA_ID = UUID.randomUUID();

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProfileQueryRepository profileQueryRepository;

    private ProfileService profileService;

    @BeforeEach
    void setUp() {
        profileService = new ProfileService(userRepository, profileQueryRepository);
    }

    @Test
    void getFailsForAnUnknownUser() {
        when(profileQueryRepository.findByUsername("ghost", ANA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.get(ANA_ID, "ghost"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("User not found.");
    }

    @Test
    void updatesOnlyTheFieldsPresent() {
        User ana = givenUser("ana", ANA_ID);
        ana.changeBio("old bio");
        when(profileQueryRepository.findByUsername("ana", ANA_ID)).thenReturn(Optional.of(profile()));

        profileService.update(ANA_ID, "ana", new UpdateProfileRequest("New Name", null));

        assertThat(ana.getDisplayName()).isEqualTo("New Name");
        assertThat(ana.getBio()).isEqualTo("old bio");
        verify(userRepository).flush();
    }

    @Test
    void cannotEditSomeoneElsesProfile() {
        User bob = givenUser("bob", UUID.randomUUID());

        assertThatThrownBy(() -> profileService.update(ANA_ID, "bob", new UpdateProfileRequest("Hacked", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You can only edit your own profile.");
        assertThat(bob.getDisplayName()).isEqualTo("bob");
        verify(profileQueryRepository, never()).findByUsername(any(), any());
    }

    @Test
    void updateFailsForAnUnknownUser() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.update(ANA_ID, "ghost", new UpdateProfileRequest("Name", null)))
                .isInstanceOf(NotFoundException.class);
    }

    private User givenUser(String username, UUID id) {
        User user = spy(new User(username + "@example.com", username, username, "hash"));
        when(user.getId()).thenReturn(id);
        when(userRepository.findByUsername(username)).thenReturn(Optional.of(user));
        return user;
    }

    private static ProfileResponse profile() {
        return new ProfileResponse("ana", "New Name", "old bio", Instant.now(), 0, 0, 0, false);
    }
}
