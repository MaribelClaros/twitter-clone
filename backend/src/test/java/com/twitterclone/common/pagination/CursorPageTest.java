package com.twitterclone.common.pagination;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CursorPageTest {

    private static final List<Cursor> ROWS = List.of(
            new Cursor(Instant.parse("2026-12-16T12:00:03Z"), UUID.randomUUID()),
            new Cursor(Instant.parse("2026-12-16T12:00:02Z"), UUID.randomUUID()),
            new Cursor(Instant.parse("2026-12-16T12:00:01Z"), UUID.randomUUID()));

    @Test
    void isTheLastPageWhenThereIsNoExtraRow() {
        CursorPage<Cursor> page = CursorPage.of(ROWS, 3, row -> row);

        assertThat(page.items()).isEqualTo(ROWS);
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void dropsTheExtraRowAndPointsAfterTheLastItem() {
        CursorPage<Cursor> page = CursorPage.of(ROWS, 2, row -> row);

        assertThat(page.items()).containsExactly(ROWS.get(0), ROWS.get(1));
        assertThat(Cursor.decode(page.nextCursor())).isEqualTo(ROWS.get(1));
    }

    @Test
    void emptyListIsTheLastPage() {
        CursorPage<Cursor> page = CursorPage.of(List.of(), 20, row -> row);

        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void mapConvertsTheItemsAndKeepsTheCursor() {
        CursorPage<Cursor> page = CursorPage.of(ROWS, 2, row -> row);

        CursorPage<UUID> mapped = page.map(Cursor::id);

        assertThat(mapped.items()).containsExactly(ROWS.get(0).id(), ROWS.get(1).id());
        assertThat(mapped.nextCursor()).isEqualTo(page.nextCursor());
    }
}
