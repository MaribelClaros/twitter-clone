package com.twitterclone.like;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.notification.NotificationRecorder;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LikeServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID TWEET = UUID.randomUUID();

    @Mock
    private LikeRepository likeRepository;

    @Mock
    private NotificationRecorder notifications;

    private LikeService likeService;

    @BeforeEach
    void setUp() {
        likeService = new LikeService(likeRepository, notifications);
    }

    @Test
    void likeReturnsTheStateAfterTheChange() {
        when(likeRepository.findStatus(USER, TWEET)).thenReturn(Optional.of(new LikeResponse(3, true)));

        assertThat(likeService.like(USER, TWEET)).isEqualTo(new LikeResponse(3, true));

        InOrder order = inOrder(likeRepository, notifications);
        order.verify(likeRepository).like(USER, TWEET);
        order.verify(notifications).liked(USER, TWEET);
        order.verify(likeRepository).findStatus(USER, TWEET);
    }

    @Test
    void unlikeReturnsTheStateAfterTheChange() {
        when(likeRepository.findStatus(USER, TWEET)).thenReturn(Optional.of(new LikeResponse(2, false)));

        assertThat(likeService.unlike(USER, TWEET)).isEqualTo(new LikeResponse(2, false));

        InOrder order = inOrder(likeRepository);
        order.verify(likeRepository).unlike(USER, TWEET);
        order.verify(likeRepository).findStatus(USER, TWEET);
        // Unliking leaves the notification: it records that the like happened
        verifyNoInteractions(notifications);
    }

    @Test
    void likeFailsWhenTheTweetDoesNotExist() {
        when(likeRepository.findStatus(USER, TWEET)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> likeService.like(USER, TWEET))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Tweet not found.");
    }

    @Test
    void unlikeFailsWhenTheTweetDoesNotExist() {
        when(likeRepository.findStatus(USER, TWEET)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> likeService.unlike(USER, TWEET)).isInstanceOf(NotFoundException.class);
    }
}
