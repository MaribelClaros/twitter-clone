package com.twitterclone.common.error;

/** A problem with one field of a request, returned in the {@code errors} property of a ProblemDetail. */
public record FieldViolation(String field, String message) {}
