package com.twitterclone.seed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class SeedService {

    // Public on purpose: the README gives it so anyone can log in to the demo. Every seeded user shares it
    static final String DEMO_PASSWORD = "flock-demo-2026";

    // Fixed, so every fresh database gets the same demo content
    static final long SEED = 2026;

    private final SeedRepository seedRepository;
    private final PasswordEncoder passwordEncoder;

    SeedService(SeedRepository seedRepository, PasswordEncoder passwordEncoder) {
        this.seedRepository = seedRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Loads the demo content if the database has no users, with dates up to {@code now}. Returns false and changes
     * nothing otherwise, so it never mixes demo data with real users and is safe to run on every startup.
     */
    @Transactional
    boolean seedIfEmpty(Instant now) {
        // Two instances starting at once would both see an empty database. The lock makes the second one wait and then
        // find the users the first one created.
        seedRepository.lockSeed();
        if (seedRepository.hasUsers()) {
            return false;
        }
        DemoData data = DemoDataGenerator.generate(SEED, now);

        // Hashed once: BCrypt is slow on purpose, and every user has the same password
        String passwordHash = passwordEncoder.encode(DEMO_PASSWORD);
        Map<String, UUID> userIds = new HashMap<>();
        for (DemoData.User user : data.users()) {
            userIds.put(user.username(), seedRepository.insertUser(user, passwordHash));
        }
        List<UUID> tweetIds = new ArrayList<>();
        for (DemoData.Tweet tweet : data.tweets()) {
            tweetIds.add(seedRepository.insertTweet(userIds.get(tweet.author()), tweet.content(), tweet.createdAt()));
        }
        for (DemoData.Follow follow : data.follows()) {
            seedRepository.insertFollow(
                    userIds.get(follow.follower()), userIds.get(follow.followee()), follow.createdAt());
        }
        for (DemoData.Like like : data.likes()) {
            seedRepository.insertLike(userIds.get(like.username()), tweetIds.get(like.tweetIndex()));
        }
        return true;
    }
}
