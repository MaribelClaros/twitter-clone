package com.twitterclone.follow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.twitterclone.common.error.BadRequestException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import com.twitterclone.follow.FollowQueryRepository.FollowRow;
import com.twitterclone.notification.NotificationRecorder;
import com.twitterclone.user.UserRepository;
import com.twitterclone.user.UserSummary;
import java.time.Instant;
import java.util.List;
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
    private FollowQueryRepository followQueryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationRecorder notifications;

    private FollowService followService;

    @BeforeEach
    void setUp() {
        followService = new FollowService(followRepository, followQueryRepository, userRepository, notifications);
    }

    @Test
    void followsAnotherUser() {
        when(userRepository.findIdByUsername("bob")).thenReturn(Optional.of(BOB));

        followService.follow(ANA, "bob");

        verify(followRepository).follow(ANA, BOB);
        verify(notifications).followed(ANA, BOB);
    }

    @Test
    void cannotFollowYourself() {
        when(userRepository.findIdByUsername("ana")).thenReturn(Optional.of(ANA));

        assertThatThrownBy(() -> followService.follow(ANA, "ana"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("You cannot follow yourself.");
        verifyNoInteractions(followRepository, notifications);
    }

    @Test
    void cannotFollowAnUnknownUser() {
        when(userRepository.findIdByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> followService.follow(ANA, "ghost"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("User not found.");
        verifyNoInteractions(followRepository, notifications);
    }

    @Test
    void cannotUnfollowAnUnknownUser() {
        when(userRepository.findIdByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> followService.unfollow(ANA, "ghost")).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(followRepository);
    }

    @Test
    void followersPageAsksForOneExtraRowAndHidesItsIdAndFollowTime() {
        FollowRow carl = row("carl", Instant.parse("2026-12-16T12:00:02Z"));
        FollowRow dana = row("dana", Instant.parse("2026-12-16T12:00:01Z"));
        when(userRepository.findIdByUsername("bob")).thenReturn(Optional.of(BOB));
        when(followQueryRepository.findFollowers(BOB, ANA, null, 2)).thenReturn(List.of(carl, dana));

        CursorPage<UserSummary> page = followService.followers(ANA, "bob", null, 1);

        assertThat(page.items()).containsExactly(carl.user());
        assertThat(Cursor.decode(page.nextCursor())).isEqualTo(carl.cursor());
    }

    @Test
    void followingPageContinuesAfterTheCursor() {
        Cursor after = new Cursor(Instant.parse("2026-12-16T12:00:03Z"), UUID.randomUUID());
        FollowRow carl = row("carl", Instant.parse("2026-12-16T12:00:02Z"));
        when(userRepository.findIdByUsername("bob")).thenReturn(Optional.of(BOB));
        when(followQueryRepository.findFollowing(BOB, ANA, after, 21)).thenReturn(List.of(carl));

        CursorPage<UserSummary> page = followService.following(ANA, "bob", after, 20);

        assertThat(page.items()).containsExactly(carl.user());
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void cannotListFollowsOfAnUnknownUser() {
        when(userRepository.findIdByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> followService.followers(ANA, "ghost", null, 20))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("User not found.");
        assertThatThrownBy(() -> followService.following(ANA, "ghost", null, 20))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(followQueryRepository);
    }

    private static FollowRow row(String username, Instant followedAt) {
        return new FollowRow(UUID.randomUUID(), followedAt, new UserSummary(username, username, "", false));
    }
}
