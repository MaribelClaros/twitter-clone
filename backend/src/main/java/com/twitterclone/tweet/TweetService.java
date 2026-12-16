package com.twitterclone.tweet;

import com.twitterclone.common.error.ForbiddenException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.util.UUID;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TweetService {

    private final TweetRepository tweetRepository;
    private final UserRepository userRepository;

    TweetService(TweetRepository tweetRepository, UserRepository userRepository) {
        this.tweetRepository = tweetRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    TweetResponse create(UUID authorId, CreateTweetRequest request) {
        User author = userRepository
                .findById(authorId)
                .orElseThrow(() -> new InsufficientAuthenticationException("The session's user no longer exists"));
        // Flushing runs the insert now, so the creation time set by the database is available for the response
        Tweet tweet = tweetRepository.saveAndFlush(new Tweet(author, request.content()));
        return TweetResponse.from(tweet);
    }

    @Transactional
    void delete(UUID userId, UUID tweetId) {
        Tweet tweet = tweetRepository.findById(tweetId).orElseThrow(() -> new NotFoundException("Tweet not found."));
        if (!tweet.getAuthor().getId().equals(userId)) {
            throw new ForbiddenException("You can only delete your own tweets.");
        }
        tweetRepository.delete(tweet);
    }
}
