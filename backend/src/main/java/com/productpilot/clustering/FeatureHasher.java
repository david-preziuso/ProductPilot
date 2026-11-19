package com.productpilot.clustering;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Deterministic 128-dimension feature hash used when an embedding provider is not configured.
 * Known product words occupy stable dimensions so related requests land near each other.
 */
public final class FeatureHasher {
    public static final int DIMS = 128;
    public static final String MODEL = "demo-hash-v1";

    private static final String[] ANCHORS = {
            "export", "report", "bulk", "dashboard", "performance", "authentication",
            "import", "billing", "notification", "mobile", "navigation", "api",
            "onboarding", "theme", "filter", "password", "crash", "usage"
    };

    private static final Map<String, String> SYNONYMS = new LinkedHashMap<>();

    static {
        synonym("download", "export");
        synonym("downloading", "export");
        synonym("downloads", "export");
        synonym("downloaded", "export");
        synonym("reports", "report");
        synonym("slow", "performance");
        synonym("slower", "performance");
        synonym("slowly", "performance");
        synonym("timeout", "performance");
        synonym("timeouts", "performance");
        synonym("login", "authentication");
        synonym("logins", "authentication");
        synonym("signin", "authentication");
        synonym("sso", "authentication");
        synonym("saml", "authentication");
        synonym("okta", "authentication");
        synonym("csv", "import");
        synonym("invoice", "billing");
        synonym("invoices", "billing");
        synonym("pdf", "billing");
        synonym("notifications", "notification");
        synonym("email", "notification");
        synonym("emails", "notification");
        synonym("phone", "mobile");
        synonym("menu", "navigation");
        synonym("nav", "navigation");
        synonym("dark", "theme");
        synonym("weekly", "usage");
        synonym("monday", "usage");
    }

    private static void synonym(String from, String to) {
        SYNONYMS.put(from, to);
    }

    private FeatureHasher() {}

    public static float[] hash(String text) {
        float[] vector = new float[DIMS];
        for (String token : tokenize(text)) {
            int anchor = anchorIndex(token);
            if (anchor >= 0) {
                vector[anchor] += 3f;
            } else {
                int h = token.hashCode();
                int idx = ANCHORS.length + Math.floorMod(h, DIMS - ANCHORS.length);
                vector[idx] += 1f;
            }
        }
        double norm = 0;
        for (float value : vector) {
            norm += value * value;
        }
        norm = Math.sqrt(norm);
        if (norm == 0) {
            return vector;
        }
        for (int i = 0; i < vector.length; i++) {
            vector[i] /= (float) norm;
        }
        return vector;
    }

    public static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String[] parts = text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();
        for (String part : parts) {
            if (part.length() < 3 || STOP.contains(part)) {
                continue;
            }
            tokens.add(SYNONYMS.getOrDefault(part, part));
        }
        return tokens;
    }

    public static int anchorIndex(String token) {
        for (int i = 0; i < ANCHORS.length; i++) {
            if (ANCHORS[i].equals(token)) {
                return i;
            }
        }
        return -1;
    }

    public static String toLiteral(float[] vector) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(vector[i]);
        }
        return builder.append(']').toString();
    }

    public static float[] fromLiteral(String literal) {
        String body = literal.trim();
        if (body.startsWith("[")) {
            body = body.substring(1);
        }
        if (body.endsWith("]")) {
            body = body.substring(0, body.length() - 1);
        }
        if (body.isBlank()) {
            return new float[DIMS];
        }
        String[] parts = body.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i].trim());
        }
        return vector;
    }

    public static double cosine(float[] left, float[] right) {
        int n = Math.min(left.length, right.length);
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < n; i++) {
            dot += left[i] * right[i];
            leftNorm += left[i] * left[i];
            rightNorm += right[i] * right[i];
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private static final java.util.Set<String> STOP = java.util.Set.of(
            "the", "and", "for", "you", "your", "our", "are", "was", "were", "with", "that", "this",
            "have", "has", "had", "not", "but", "can", "could", "would", "please", "just", "from",
            "they", "them", "their", "into", "over", "after", "before", "about", "still", "every",
            "there", "here", "when", "what", "how", "why", "all", "any", "more", "than", "then",
            "its", "it's", "i'm", "we're", "don't", "does", "did", "doing", "been", "being", "also",
            "very", "really", "need", "needs", "want", "wants", "get", "got", "one", "two"
    );
}
