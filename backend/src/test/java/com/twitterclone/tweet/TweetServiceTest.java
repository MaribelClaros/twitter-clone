package com.twitterclone.tweet;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.twitterclone.common.error.ForbiddenException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.InsufficientAuthenticationException;

@ExtendWith(MockitoExtension.class)
class TweetServiceTest {

    private static final UUID AUTHOR_ID = UUID.randomUUID();
    private static final UUID TWEET_ID = UUID.randomUUID();

    @Mock
    private TweetRepository tweetRepository;

    @Mock
    private UserRepository userRepository;

    private TweetService tweetService;

    @BeforeEach
    void setUp() {
        tweetService = new TweetService(tweetRepository, userRepository);
    }

    @Test
    void doesNotCreateTweetWhenTheSessionUserNoLongerExists() {
        when(userRepository.findById(AUTHOR_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tweetService.create(AUTHOR_ID, new CreateTweetRequest("hello")))
                .isInstanceOf(InsufficientAuthenticationException.class);
        verify(tweetRepository, never()).saveAndFlush(any());
    }

    @Test
    void deletesOwnTweet() {
        Tweet tweet = givenTweetBy(AUTHOR_ID);

        tweetService.delete(AUTHOR_ID, TWEET_ID);

        verify(tweetRepository).delete(tweet);
    }

    @Test
    void doesNotDeleteSomeoneElsesTweet() {
        givenTweetBy(UUID.randomUUID());

        assertThatThrownBy(() -> tweetService.delete(AUTHOR_ID, TWEET_ID))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You can only delete your own tweets.");
        verify(tweetRepository, never()).delete(any());
    }

    @Test
    void failsWhenTheTweetDoesNotExist() {
        when(tweetRepository.findById(TWEET_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tweetService.delete(AUTHOR_ID, TWEET_ID))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Tweet not found.");
    }

    private Tweet givenTweetBy(UUID authorId) {
        User author = mock(User.class);
        when(author.getId()).thenReturn(authorId);
        Tweet tweet = new Tweet(author, "hello");
        when(tweetRepository.findById(TWEET_ID)).thenReturn(Optional.of(tweet));
        return tweet;
    }
}
