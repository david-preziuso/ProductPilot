package com.productpilot.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.Sentiment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AiOutputValidator {
    private AiOutputValidator() {}

    public record Validated(
            FeedbackCategory category,
            String summary,
            String problem,
            String productArea,
            PriorityLevel urgency,
            Sentiment sentiment,
            List<String> labels,
            String supportingText,
            double confidence,
            boolean quoteDropped
    ) {}

    public static Validated validate(JsonNode node, String originalText) {
        FeedbackCategory category = enumValue(FeedbackCategory.class, node.path("category").asText(""), FeedbackCategory.OTHER);
        String summary = clip(text(node, "summary"), 400);
        if (summary.isBlank()) {
            summary = UntrustedText.quote(originalText, 140);
        }
        String problem = clip(text(node, "problem"), 2000);
        if (problem.isBlank()) {
            problem = "The customer wrote: " + summary;
        }
        String productArea = clip(text(node, "productArea"), 120);
        PriorityLevel urgency = enumValue(PriorityLevel.class, node.path("urgency").asText(""), PriorityLevel.MEDIUM);
        Sentiment sentiment = enumValue(Sentiment.class, node.path("sentiment").asText(""), Sentiment.NEUTRAL);
        List<String> labels = new ArrayList<>();
        node.path("labels").forEach(item -> {
            String label = clip(item.asText(""), 40);
            if (!label.isBlank() && labels.size() < 8) {
                labels.add(label);
            }
        });
        String supporting = text(node, "supportingText");
        boolean dropped = false;
        if (!supporting.isBlank() && !UntrustedText.containsQuote(originalText, supporting)) {
            supporting = "";
            dropped = true;
        }
        if (supporting.isBlank()) {
            supporting = UntrustedText.quote(originalText, 180);
        }
        double confidence = node.path("confidence").asDouble(0.5);
        if (Double.isNaN(confidence) || confidence < 0 || confidence > 1) {
            confidence = 0.5;
        }
        if (dropped) {
            confidence = Math.min(confidence, 0.45);
        }
        return new Validated(category, summary, problem, blankToNull(productArea), urgency, sentiment, labels,
                supporting, Math.round(confidence * 1000.0) / 1000.0, dropped);
    }

    private static String text(JsonNode node, String field) {
        return node.path(field).asText("").trim();
    }

    private static String clip(String value, int max) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String raw, E fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_'));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
