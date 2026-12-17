package com.twitterclone.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.twitterclone.user.UserSummary;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    private static final UUID VIEWER = UUID.randomUUID();

    @Mock
    private UserSearchRepository userSearchRepository;

    private SearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new SearchService(userSearchRepository);
    }

    @Test
    void searchesTheTextWithoutSurroundingWhitespaceForTheMaximumResults() {
        List<UserSummary> users = List.of(new UserSummary("ana", "Ana", "", false));
        when(userSearchRepository.search("ana b", VIEWER, 20)).thenReturn(users);

        assertThat(searchService.searchUsers(VIEWER, "  ana b\t").items()).isEqualTo(users);
    }
}
