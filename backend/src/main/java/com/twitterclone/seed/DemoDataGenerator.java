package com.twitterclone.seed;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import net.datafaker.Faker;

/**
 * Builds the demo content. The same seed always gives the same users, tweets, follows and likes. Only the dates move,
 * since they are placed relative to {@code now} so the demo always looks recent.
 */
final class DemoDataGenerator {

    static final String DEMO_EMAIL = "demo@flock.dev";
    static final String DEMO_USERNAME = "demo";

    static final int USERS = 12;
    static final int MIN_TWEETS = 5;
    static final int MAX_TWEETS = 15;
    static final int MIN_FOLLOWS = 3;
    static final int MAX_FOLLOWS = 7;
    static final Duration ACTIVITY_WINDOW = Duration.ofDays(14);

    // Chance that a user likes a tweet of someone they follow
    private static final double LIKE_PROBABILITY = 0.3;
    private static final int USERNAME_MAX_LENGTH = 15;
    private static final List<Function<Faker, String>> TWEET_TEMPLATES = List.of(
            faker -> "Trying " + faker.food().dish() + " tonight. Wish me luck.",
            faker -> "Coffee of the day: " + faker.coffee().variety() + ". "
                    + faker.coffee().notes() + ".",
            faker -> "Weather in " + faker.address().city() + ": "
                    + faker.weather().description().toLowerCase(Locale.ROOT) + ".",
            faker -> "New hobby unlocked: " + faker.hobby().activity() + ".",
            faker -> "Learning " + faker.programmingLanguage().name() + " this week. So far so good.",
            faker -> "Looking for " + faker.book().genre().toLowerCase(Locale.ROOT) + " recommendations. Go!",
            faker -> "Spent the morning " + faker.hacker().ingverb() + " the "
                    + faker.hacker().adjective() + " " + faker.hacker().noun() + ".");

    private DemoDataGenerator() {}

    static DemoData generate(long seed, Instant now) {
        Random random = new Random(seed);
        Faker faker = new Faker(Locale.ENGLISH, random);
        // Whole seconds, so the content does not depend on the precision of the clock
        Instant end = now.truncatedTo(ChronoUnit.SECONDS);

        List<DemoData.User> users = users(faker, random, end);
        List<DemoData.Tweet> tweets = new ArrayList<>();
        for (DemoData.User user : users) {
            int count = between(random, MIN_TWEETS, MAX_TWEETS);
            for (int i = 0; i < count; i++) {
                String content = TWEET_TEMPLATES
                        .get(random.nextInt(TWEET_TEMPLATES.size()))
                        .apply(faker);
                tweets.add(new DemoData.Tweet(user.username(), content, recent(random, end)));
            }
        }

        List<DemoData.Follow> follows = new ArrayList<>();
        for (DemoData.User user : users) {
            List<DemoData.User> others = new ArrayList<>(users);
            others.remove(user);
            Collections.shuffle(others, random);
            for (DemoData.User followee : others.subList(0, between(random, MIN_FOLLOWS, MAX_FOLLOWS))) {
                follows.add(new DemoData.Follow(user.username(), followee.username(), recent(random, end)));
            }
        }

        List<DemoData.Like> likes = new ArrayList<>();
        for (DemoData.Follow follow : follows) {
            for (int i = 0; i < tweets.size(); i++) {
                if (tweets.get(i).author().equals(follow.followee()) && random.nextDouble() < LIKE_PROBABILITY) {
                    likes.add(new DemoData.Like(follow.follower(), i));
                }
            }
        }

        return new DemoData(List.copyOf(users), List.copyOf(tweets), List.copyOf(follows), List.copyOf(likes));
    }

    private static List<DemoData.User> users(Faker faker, Random random, Instant end) {
        List<DemoData.User> users = new ArrayList<>();
        // Every user joined before the activity window, so no tweet is older than its author
        Instant joinedBefore = end.minus(ACTIVITY_WINDOW);
        users.add(new DemoData.User(
                DEMO_EMAIL,
                DEMO_USERNAME,
                "Demo User",
                "The account to try the app with. Every other user is made up.",
                joinedBefore.minus(Duration.ofDays(30))));

        Set<String> usernames = new HashSet<>(Set.of(DEMO_USERNAME));
        while (users.size() < USERS) {
            String firstName = faker.name().firstName();
            String lastName = faker.name().lastName();
            String username = uniqueUsername(firstName + "_" + lastName, usernames);
            String bio =
                    faker.job().title() + ". Into " + faker.hobby().activity().toLowerCase(Locale.ROOT) + ".";
            Instant joinedAt = joinedBefore.minusSeconds(
                    random.nextLong(Duration.ofDays(365).toSeconds()));
            users.add(
                    new DemoData.User(username + "@example.com", username, firstName + " " + lastName, bio, joinedAt));
        }
        return users;
    }

    // Usernames allow only letters, digits and underscores, up to 15 characters
    static String uniqueUsername(String name, Set<String> taken) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        base = base.substring(0, Math.min(base.length(), USERNAME_MAX_LENGTH));
        String username = base;
        for (int suffix = 2; username.length() < 3 || !taken.add(username); suffix++) {
            String digits = Integer.toString(suffix);
            username = base.substring(0, Math.min(base.length(), USERNAME_MAX_LENGTH - digits.length())) + digits;
        }
        return username;
    }

    private static Instant recent(Random random, Instant end) {
        return end.minusSeconds(random.nextLong(ACTIVITY_WINDOW.toSeconds()));
    }

    private static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }
}
