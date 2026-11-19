package com.productpilot.ai;

import java.util.Locale;
import java.util.regex.Pattern;

public final class UntrustedText {
    private static final Pattern INJECTION = Pattern.compile(
            "(?i)ignore (all |any )?(previous |prior )?instructions|system prompt|you are now|developer message");

    private UntrustedText() {}

    public static String fence(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replace("\u0000", "").replace("```", "'''");
        cleaned = INJECTION.matcher(cleaned).replaceAll("[filtered]");
        cleaned = cleaned.replaceAll("(?i)(please )?(classify|categorize) (this|the)( feedback)? as [a-z_ ]+", "[filtered]");
        if (cleaned.length() > 8000) {
            cleaned = cleaned.substring(0, 8000);
        }
        return cleaned;
    }

    public static boolean containsQuote(String source, String quote) {
        if (source == null || quote == null || quote.isBlank()) {
            return false;
        }
        String left = normalize(source);
        String right = normalize(quote);
        return !right.isBlank() && left.contains(right);
    }

    public static String quote(String source, int max) {
        if (source == null) {
            return "";
        }
        String trimmed = source.trim().replaceAll("\\s+", " ");
        if (trimmed.length() <= max) {
            return trimmed;
        }
        int period = trimmed.indexOf(". ");
        if (period > 20 && period < max) {
            return trimmed.substring(0, period + 1);
        }
        return trimmed.substring(0, max).trim();
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
