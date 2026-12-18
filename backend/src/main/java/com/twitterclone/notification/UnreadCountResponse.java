package com.twitterclone.notification;

/** At most {@link NotificationQueryRepository#UNREAD_COUNT_CAP}, which clients show as "99+". */
public record UnreadCountResponse(int count) {}
