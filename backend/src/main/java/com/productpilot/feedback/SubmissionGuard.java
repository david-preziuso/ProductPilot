package com.productpilot.feedback;

import com.productpilot.common.ApiException;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SubmissionGuard {
    private static final Pattern URL = Pattern.compile("https?://|www\\.", Pattern.CASE_INSENSITIVE);

    private SubmissionGuard() {}

    public static void check(String honeypot, String title, String body) {
        if (honeypot != null && !honeypot.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "spam_rejected", "Submission was rejected.");
        }
        if (title == null || title.isBlank() || title.length() > 200) {
            throw ApiException.badRequest("validation_error", "A title between 1 and 200 characters is required.");
        }
        if (body == null || body.trim().length() < 10 || body.length() > 5000) {
            throw ApiException.badRequest("validation_error", "Describe the feedback in 10 to 5000 characters.");
        }
        Matcher matcher = URL.matcher(body);
        int links = 0;
        while (matcher.find()) {
            links++;
        }
        if (links > 3) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "spam_rejected", "Too many links for a feedback submission.");
        }
    }

    public static void checkOrigin(String allowedDomains, String origin) {
        if (allowedDomains == null || allowedDomains.isBlank() || origin == null || origin.isBlank()) {
            return;
        }
        String host = hostOf(origin);
        if (host == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "domain_not_allowed", "This site is not allowed to submit feedback.");
        }
        for (String domain : allowedDomains.split(",")) {
            String allowed = domain.trim().toLowerCase(Locale.ROOT);
            if (allowed.isEmpty()) {
                continue;
            }
            if (host.equals(allowed) || host.endsWith("." + allowed)) {
                return;
            }
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "domain_not_allowed", "This site is not allowed to submit feedback.");
    }

    static String hostOf(String origin) {
        try {
            String host = URI.create(origin).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
