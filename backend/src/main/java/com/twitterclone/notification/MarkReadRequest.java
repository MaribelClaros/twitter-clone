package com.twitterclone.notification;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Marks as read the newest notification the client showed and every older one. Naming it, instead of marking all,
 * keeps a notification that arrived after the list loaded unread, so it is never lost unseen.
 */
public record MarkReadRequest(@NotNull UUID upToId) {}
