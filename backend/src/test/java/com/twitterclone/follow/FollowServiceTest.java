package com.twitterclone.follow;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.twitterclone.common.error.BadRequestException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.user.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID BOB = UUID.randomUUID();

    @Mock
    private FollowRepository followRepository;

    @Mock
    private UserRepository userRepository;

    private FollowService followService;

    @BeforeEach
    void setUp() {
        followService = new FollowService(followRepository, userRepository);
    }

    @Test
    void followsAnotherUser() {
        when(userRepository.findIdByUsername("bob")).thenReturn(Optional.of(BOB));

        followService.follow(ANA, "bob");

        verify(followRepository).follow(ANA, BOB);
    }

    @Test
    void cannotFollowYourself() {
        when(userRepository.findIdByUsername("ana")).thenReturn(Optional.of(ANA));

        assertThatThrownBy(() -> followService.follow(ANA, "ana"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("You cannot follow yourself.");
        verifyNoInteractions(followRepository);
    }

    @Test
    void cannotFollowAnUnknownUser() {
        when(userRepository.findIdByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> followService.follow(ANA, "ghost"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("User not found.");
        verifyNoInteractions(followRepository);
    }

    @Test
    void cannotUnfollowAnUnknownUser() {
        when(userRepository.findIdByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> followService.unfollow(ANA, "ghost")).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(followRepository);
    }
}
