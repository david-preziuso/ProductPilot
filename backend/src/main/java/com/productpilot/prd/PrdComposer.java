package com.productpilot.prd;

import com.productpilot.ai.UntrustedText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PrdComposer {
    private PrdComposer() {}

    public record Evidence(String feedbackId, String customerName, String quote) {}

    public static Map<String, Object> compose(String title, String problem, String description, List<Evidence> evidence,
                                             Integer effort, Integer alignment, Integer impact, boolean demo) {
        List<Map<String, Object>> quotes = new ArrayList<>();
        List<String> evidenceIds = new ArrayList<>();
        for (Evidence item : evidence) {
            Map<String, Object> quote = new LinkedHashMap<>();
            quote.put("feedbackId", item.feedbackId());
            quote.put("customerName", item.customerName());
            quote.put("quote", item.quote());
            quote.put("verified", true);
            quote.put("origin", "customer");
            quotes.add(quote);
            evidenceIds.add(item.feedbackId());
        }
        String solution = suggestion(title + " " + problem);
        List<String> missing = new ArrayList<>();
        if (impact == null) {
            missing.add("Business impact was not recorded. No revenue or retention number is inferred.");
        }
        if (effort == null) {
            missing.add("Engineering effort was not estimated.");
        }
        if (alignment == null) {
            missing.add("Strategic alignment was not set.");
        }
        if (evidence.isEmpty()) {
            missing.add("No customer feedback is linked yet. The problem statement is the only source.");
        }
        missing.add("No baseline success metric was found in the customer evidence.");

        Map<String, Object> story = new LinkedHashMap<>();
        story.put("story", "As a customer affected by \"" + title + "\", I want the team to remove the blocker described in my feedback so I can finish the job without the workaround.");
        story.put("acceptanceCriteria", List.of(
                "The workflow covers the problem statement.",
                "A person can trace the requirement back to the verified quotes in this PRD.",
                "The change does not claim a business result that is not in the evidence."
        ));
        story.put("origin", "suggestion");

        Map<String, Object> requirement = new LinkedHashMap<>();
        requirement.put("id", "FR-1");
        requirement.put("text", "Address this problem: " + problem);
        requirement.put("origin", "suggestion");
        requirement.put("evidenceFeedbackIds", evidenceIds);

        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("executiveSummary", evidence.size() + " linked customer " + (evidence.size() == 1 ? "submission describes" : "submissions describe")
                + " \"" + title + "\". The proposed solution below is a suggestion for review, separate from the customer quotes.");
        doc.put("customerProblem", problem);
        doc.put("evidence", quotes);
        doc.put("targetUsers", evidence.isEmpty() ? "Not enough customer records to name a segment."
                : "Customers who submitted the linked feedback. " + evidence.size() + " submission(s) are attached.");
        doc.put("proposedSolution", solution);
        doc.put("solutionOrigin", demo ? "demo-suggestion" : "ai-suggestion");
        doc.put("goals", List.of("Remove the customer problem stated above for the people who reported it."));
        doc.put("nonGoals", List.of("Do not expand into adjacent features that nobody in the evidence asked for.",
                "Do not treat this suggestion as an approved commitment until a person approves the PRD."));
        doc.put("functionalRequirements", List.of(requirement));
        doc.put("nonFunctionalRequirements", List.of("Keep customer quotes unchanged when this document is edited.",
                "State missing estimates instead of filling them in."));
        doc.put("userStories", List.of(story));
        doc.put("dependencies", List.of(description == null || description.isBlank()
                ? "No dependency was recorded." : "Notes from the team: " + UntrustedText.quote(description, 240)));
        doc.put("risks", List.of("The suggestion may not match what customers would accept. Review the quotes before committing engineering time."));
        doc.put("openQuestions", List.of("What would a successful outcome look like for the customers quoted here?",
                "Is there a constraint, such as security or billing, that the feedback does not mention?"));
        doc.put("successMetrics", List.of("No baseline metric was found in the evidence. Define one before setting a target."));
        doc.put("missingInformation", missing);
        return doc;
    }

    private static String suggestion(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("export") || lower.contains("download") || lower.contains("report")) {
            return "Suggestion, not a customer specification: let a person select more than one report and download them together. Confirm the file format with the customers who asked.";
        }
        if (lower.contains("dashboard") || lower.contains("slow") || lower.contains("performance")) {
            return "Suggestion, not a customer specification: find which dashboard query is slow and set a response-time budget the team can test. The quotes describe slowness; they do not name a root cause.";
        }
        if (lower.contains("sso") || lower.contains("login") || lower.contains("authentication")) {
            return "Suggestion, not a customer specification: reproduce the sign-in failure with the identity provider mentioned in the quotes and fix that path before changing unrelated login screens.";
        }
        if (lower.contains("csv") || lower.contains("import")) {
            return "Suggestion, not a customer specification: show the row and reason when an import fails, and accept the file shapes described in the quotes.";
        }
        if (lower.contains("invoice") || lower.contains("pdf") || lower.contains("billing")) {
            return "Suggestion, not a customer specification: add a PDF download for an invoice the customer can already see. Do not invent tax or payment behavior.";
        }
        if (lower.contains("mobile") || lower.contains("navigation")) {
            return "Suggestion, not a customer specification: make the destinations customers could not find reachable on a phone without hiding them behind an unlabeled control.";
        }
        return "Suggestion, not a customer specification: design the smallest change that removes the problem in the statement. Keep anything not supported by a quote out of the requirement.";
    }
}
