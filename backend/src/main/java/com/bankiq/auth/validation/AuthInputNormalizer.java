package com.bankiq.auth.validation;

import java.util.Locale;
import java.util.regex.Pattern;

public final class AuthInputNormalizer {

    public static final String INDIAN_MOBILE = "[6-9][0-9]{9}";
    private static final Pattern INDIAN_MOBILE_INPUT =
            Pattern.compile("(?:\\+91[ -]?|0)?(" + INDIAN_MOBILE + ")");

    private AuthInputNormalizer() {
    }

    /** Strips surrounding whitespace and lowercases with a locale-independent rule. */
    public static String email(String value) {
        return value == null ? null : value.strip().toLowerCase(Locale.ROOT);
    }

    /** Accepts ten digits, an initial 0, or +91 with an optional space or hyphen. */
    public static String phone(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        var match = INDIAN_MOBILE_INPUT.matcher(stripped);
        return match.matches() ? match.group(1) : stripped;
    }

    /** Strips surrounding whitespace from profile text while preserving interior whitespace. */
    public static String profileText(String value) {
        return value == null ? null : value.strip();
    }
}
