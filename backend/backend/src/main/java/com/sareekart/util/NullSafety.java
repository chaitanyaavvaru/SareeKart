package com.sareekart.util;

import com.sareekart.exception.BadRequestException;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;

/**
 * Null-safety helpers annotated with Spring's {@link NonNull} contract so
 * runtime checks and static null analysis align cleanly.
 */
public final class NullSafety {

    private NullSafety() {
    }

    @NonNull
    public static <T> T requireNonNull(@Nullable T value, String name) {
        if (value == null) {
            throw new BadRequestException(name + " must not be null");
        }
        return value;
    }

    @NonNull
    public static <T> T requirePresent(@Nullable T value, String message) {
        if (value == null) {
            throw new IllegalStateException(message);
        }
        return value;
    }
}
