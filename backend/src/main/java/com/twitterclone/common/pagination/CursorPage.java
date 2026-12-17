package com.twitterclone.common.pagination;

import java.util.List;
import java.util.function.Function;

/** A page of a list paginated by cursor. {@code nextCursor} is null on the last page. */
public record CursorPage<T>(List<T> items, String nextCursor) {

    /** Page size when the client does not ask for one. A string because annotation defaults must be constants. */
    public static final String DEFAULT_SIZE = "20";

    public static final int MAX_SIZE = 50;

    /**
     * Builds the page from up to {@code size + 1} rows. The extra row is only fetched to know whether there is a next
     * page and is not returned.
     */
    public static <T> CursorPage<T> of(List<T> rows, int size, Function<T, Cursor> cursorOf) {
        if (rows.size() <= size) {
            return new CursorPage<>(List.copyOf(rows), null);
        }
        List<T> items = List.copyOf(rows.subList(0, size));
        return new CursorPage<>(items, cursorOf.apply(items.getLast()).encode());
    }

    /** The same page with each item converted, for rows that carry data the response does not expose. */
    public <R> CursorPage<R> map(Function<T, R> mapper) {
        return new CursorPage<>(items.stream().map(mapper).toList(), nextCursor);
    }
}
