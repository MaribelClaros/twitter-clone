package com.twitterclone.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.tweet.Tweet;
import com.twitterclone.user.User;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DemoDataGeneratorTest {

    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final DemoData DATA = DemoDataGenerator.generate(SeedService.SEED, NOW);

    @Test
    void theSameSeedAlwaysGivesTheSameData() {
        assertThat(DemoDataGenerator.generate(SeedService.SEED, NOW)).isEqualTo(DATA);
    }

    @Test
    void anotherSeedGivesOtherData() {
        assertThat(DemoDataGenerator.generate(SeedService.SEED + 1, NOW).users())
                .isNotEqualTo(DATA.users());
    }

    @Test
    void hasTwelveUsersStartingWithTheDemoUser() {
        assertThat(DATA.users()).hasSize(DemoDataGenerator.USERS);
        assertThat(DATA.users().getFirst().email()).isEqualTo("demo@flock.dev");
        assertThat(DATA.users().getFirst().username()).isEqualTo("demo");
    }

    @Test
    void usersPassTheSameRulesAsRegistration() {
        assertThat(DATA.users()).allSatisfy(user -> {
            assertThat(user.username()).matches(User.USERNAME_PATTERN);
            assertThat(user.email()).isEqualTo(user.email().toLowerCase());
            assertThat(codePoints(user.displayName())).isBetween(1, User.DISPLAY_NAME_MAX_LENGTH);
            assertThat(codePoints(user.bio())).isLessThanOrEqualTo(User.BIO_MAX_LENGTH);
        });
        assertThat(DATA.users().stream().map(user -> user.username().toLowerCase()))
                .doesNotHaveDuplicates();
        assertThat(DATA.users().stream().map(DemoData.User::email)).doesNotHaveDuplicates();
    }

    @Test
    void everyUserHasFiveToFifteenValidTweets() {
        Map<String, Long> tweetsPerUser =
                DATA.tweets().stream().collect(Collectors.groupingBy(DemoData.Tweet::author, Collectors.counting()));

        assertThat(tweetsPerUser).containsOnlyKeys(usernames());
        assertThat(tweetsPerUser.values()).allSatisfy(count -> assertThat(count).isBetween(5L, 15L));
        assertThat(DATA.tweets()).allSatisfy(tweet -> {
            assertThat(tweet.content()).isNotBlank();
            assertThat(codePoints(tweet.content())).isLessThanOrEqualTo(Tweet.CONTENT_MAX_LENGTH);
        });
    }

    @Test
    void activityHappensInTheLastFourteenDaysAfterEveryoneJoined() {
        Instant windowStart = NOW.minus(DemoDataGenerator.ACTIVITY_WINDOW);

        assertThat(DATA.tweets())
                .allSatisfy(tweet -> assertThat(tweet.createdAt()).isBetween(windowStart, NOW));
        assertThat(DATA.follows())
                .allSatisfy(follow -> assertThat(follow.createdAt()).isBetween(windowStart, NOW));
        assertThat(DATA.users()).allSatisfy(user -> assertThat(user.createdAt()).isBefore(windowStart));
    }

    @Test
    void everyUserFollowsThreeToSevenOthers() {
        Map<String, List<String>> followees = DATA.follows().stream()
                .collect(Collectors.groupingBy(
                        DemoData.Follow::follower, Collectors.mapping(DemoData.Follow::followee, Collectors.toList())));

        assertThat(followees).containsOnlyKeys(usernames());
        assertThat(followees).allSatisfy((follower, followed) -> {
            assertThat(followed).hasSizeBetween(3, 7).doesNotHaveDuplicates().doesNotContain(follower);
            assertThat(followed).allSatisfy(followee -> assertThat(usernames()).contains(followee));
        });
    }

    @Test
    void usersLikeOnlyTweetsOfPeopleTheyFollowAndEachOnce() {
        Set<String> follows = DATA.follows().stream()
                .map(follow -> follow.follower() + ">" + follow.followee())
                .collect(Collectors.toSet());

        assertThat(DATA.likes()).isNotEmpty().doesNotHaveDuplicates();
        assertThat(DATA.likes())
                .allSatisfy(like -> assertThat(follows)
                        .contains(like.username() + ">"
                                + DATA.tweets().get(like.tweetIndex()).author()));
    }

    @Test
    void usernamesKeepOnlyAllowedCharactersAndAddANumberWhenTaken() {
        Set<String> taken = new HashSet<>();

        assertThat(DemoDataGenerator.uniqueUsername("Mary-Jane_O'Neil", taken)).isEqualTo("maryjane_oneil");
        assertThat(DemoDataGenerator.uniqueUsername("Mary-Jane_O'Neil", taken)).isEqualTo("maryjane_oneil2");
        assertThat(DemoDataGenerator.uniqueUsername("Bartholomew_Featherstone", taken))
                .isEqualTo("bartholomew_fea");
        assertThat(DemoDataGenerator.uniqueUsername("Bartholomew_Featherstone", taken))
                .isEqualTo("bartholomew_fe2");
        assertThat(DemoDataGenerator.uniqueUsername("Al", taken)).isEqualTo("al2");
    }

    private static Set<String> usernames() {
        return DATA.users().stream().map(DemoData.User::username).collect(Collectors.toCollection(HashSet::new));
    }

    private static int codePoints(String text) {
        return text.codePointCount(0, text.length());
    }
}
