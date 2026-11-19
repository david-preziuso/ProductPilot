package com.productpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.productpilot.clustering.FeatureHasher;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.Sentiment;

import java.util.List;
import java.util.Locale;

public final class DemoAnalyzer {
    private final ObjectMapper mapper;

    public DemoAnalyzer(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public AiOutputValidator.Validated analyze(String title, String body, String areaHint) {
        String text = ((title == null ? "" : title) + "\n" + (body == null ? "" : body)).toLowerCase(Locale.ROOT);
        String fenced = UntrustedText.fence(text);
        FeedbackCategory category = category(fenced);
        PriorityLevel urgency = urgency(fenced);
        Sentiment sentiment = sentiment(fenced);
        String area = areaHint == null || areaHint.isBlank() ? area(fenced) : areaHint.trim();
        List<String> labels = FeatureHasher.tokenize(title + " " + body).stream().distinct().limit(5).toList();
        ObjectNode node = mapper.createObjectNode();
        node.put("category", category.name());
        node.put("summary", UntrustedText.quote(body, 140));
        node.put("problem", "The customer wrote: " + UntrustedText.quote(body, 240));
        node.put("productArea", area == null ? "" : area);
        node.put("urgency", urgency.name());
        node.put("sentiment", sentiment.name());
        ArrayNode labelNode = node.putArray("labels");
        labels.forEach(labelNode::add);
        node.put("supportingText", UntrustedText.quote(body, 180));
        node.put("confidence", confidence(fenced, category));
        return AiOutputValidator.validate(node, body == null ? "" : body);
    }

    private static FeedbackCategory category(String text) {
        if (contains(text, "how do i", "how do we", "how to", "what does", "what is", "can you explain", "help me understand")) {
            return FeedbackCategory.SUPPORT_QUESTION;
        }
        if (contains(text, "crash", "error", "bug", "broken", "fails", "failed", "failure", "500", "invalid_grant", "can't sign", "cannot sign", "won't load")) {
            return FeedbackCategory.BUG;
        }
        if (contains(text, "confusing", "hard to find", "couldn't figure", "could not figure", "don't understand", "hides", "navigation")) {
            return FeedbackCategory.USABILITY;
        }
        if (contains(text, "wish", "please add", "would love", "would be great", "could you add", "feature", "need a way", "needs a")) {
            return FeedbackCategory.FEATURE_REQUEST;
        }
        if (contains(text, "slow", "noisy", "too many", "faster", "digest", "speed up", "takes too long", "painfully")) {
            return FeedbackCategory.IMPROVEMENT;
        }
        if (contains(text, "thanks", "thank you", "love the", "glad it")) {
            return FeedbackCategory.OTHER;
        }
        if (contains(text, "export", "download", "pdf", "dark mode", "shortcut", "api")) {
            return FeedbackCategory.FEATURE_REQUEST;
        }
        return FeedbackCategory.OTHER;
    }

    private static PriorityLevel urgency(String text) {
        if (contains(text, "urgent", "asap", "blocker", "can't sign", "cannot sign", "production down")) {
            return PriorityLevel.URGENT;
        }
        if (contains(text, "blocked", "broken", "crash", "fails", "500")) {
            return PriorityLevel.HIGH;
        }
        if (contains(text, "nice to have", "whenever", "someday")) {
            return PriorityLevel.LOW;
        }
        return PriorityLevel.MEDIUM;
    }

    private static Sentiment sentiment(String text) {
        if (contains(text, "thanks", "thank you", "love", "glad", "great")) {
            return Sentiment.POSITIVE;
        }
        if (contains(text, "broken", "fail", "error", "frustrat", "noisy", "painfully", "crash", "hate")) {
            return Sentiment.NEGATIVE;
        }
        return Sentiment.NEUTRAL;
    }

    private static String area(String text) {
        if (contains(text, "export", "report", "download")) return "Reports";
        if (contains(text, "dashboard", "slow", "load")) return "Dashboard";
        if (contains(text, "sso", "login", "saml", "okta", "sign in")) return "Authentication";
        if (contains(text, "csv", "import")) return "Imports";
        if (contains(text, "invoice", "billing", "pdf")) return "Billing";
        if (contains(text, "notification", "email digest", "emails")) return "Notifications";
        if (contains(text, "mobile", "phone")) return "Mobile";
        if (contains(text, "api")) return "API";
        if (contains(text, "onboarding", "checklist")) return "Onboarding";
        if (contains(text, "dark")) return "Appearance";
        return null;
    }

    private static double confidence(String text, FeedbackCategory category) {
        int hits = 0;
        if (category != FeedbackCategory.OTHER) hits++;
        if (area(text) != null) hits++;
        if (contains(text, "please", "wish", "broken", "how do")) hits++;
        return switch (hits) {
            case 0, 1 -> 0.58;
            case 2 -> 0.74;
            default -> 0.84;
        };
    }

    private static boolean contains(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
