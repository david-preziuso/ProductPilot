package com.productpilot.ai;

import com.productpilot.customer.CustomerCounter;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.RoadmapStatus;
import com.productpilot.persistence.CustomerRepository;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.ProductOpportunity;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.OpportunityFeedbackLinkRepository;
import com.productpilot.persistence.ProductOpportunityRepository;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class ChatService {
    private final WorkspaceAccess access;
    private final FeedbackRepository feedback;
    private final ProductOpportunityRepository opportunities;
    private final OpportunityFeedbackLinkRepository links;
    private final CustomerRepository customers;

    public ChatService(WorkspaceAccess access, FeedbackRepository feedback, ProductOpportunityRepository opportunities,
                       OpportunityFeedbackLinkRepository links, CustomerRepository customers) {
        this.access = access;
        this.feedback = feedback;
        this.opportunities = opportunities;
        this.links = links;
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public Answer ask(UUID workspaceId, String question) {
        access.requireMember(workspaceId);
        if (question == null || question.isBlank()) {
            throw com.productpilot.common.ApiException.badRequest("validation_error", "Ask a question about this workspace.");
        }
        String q = question.toLowerCase(Locale.ROOT);
        List<Feedback> all = feedback.findByWorkspaceId(workspaceId);
        List<ProductOpportunity> opps = opportunities.findByWorkspaceIdOrderByPriorityScoreDesc(workspaceId);
        Intent intent = intent(q);
        return switch (intent) {
            case COMPLAINTS -> complaints(question, all);
            case FEATURES -> features(question, all);
            case PRIORITIZE -> prioritize(question, opps);
            case WHY -> why(question, opps);
            case TRENDING -> trending(question, all);
            case UNADDRESSED -> unaddressed(question, all, opps);
            case GENERAL -> general(question, all, opps);
        };
    }

    private Answer complaints(String question, List<Feedback> all) {
        List<Feedback> rows = all.stream().filter(item -> item.category == FeedbackCategory.BUG
                || item.category == FeedbackCategory.USABILITY || item.category == FeedbackCategory.IMPROVEMENT).toList();
        Map<String, List<Feedback>> groups = group(rows);
        return rankedAnswer(question, "The biggest complaint groups in this workspace are based on bug, usability, and improvement feedback.",
                groups, "No complaint-category feedback is stored yet.",
                List.of("Business impact is not inferred from complaint volume."));
    }

    private Answer features(String question, List<Feedback> all) {
        List<Feedback> rows = all.stream().filter(item -> item.category == FeedbackCategory.FEATURE_REQUEST).toList();
        return rankedAnswer(question, "Feature requests, counted by distinct customers rather than raw submissions:",
                group(rows), "No feature requests are stored yet.",
                List.of("A request from one customer is not treated as a request from their whole company."));
    }

    private Answer prioritize(String question, List<ProductOpportunity> opps) {
        List<ProductOpportunity> open = opps.stream()
                .filter(item -> item.status != RoadmapStatus.SHIPPED && item.status != RoadmapStatus.DECLINED)
                .limit(3).toList();
        if (open.isEmpty()) {
            return new Answer(question, "There are no open opportunities to prioritize.", false, List.of(),
                    List.of("Shipped and declined items were left out of this recommendation."), true);
        }
        StringBuilder text = new StringBuilder("These are the highest scored open opportunities. The scores were calculated from your weights. This does not change the roadmap until someone moves a card.\n\n");
        List<Citation> citations = new ArrayList<>();
        List<String> uncertainty = new ArrayList<>();
        for (ProductOpportunity opportunity : open) {
            text.append("• ").append(opportunity.title).append(" — score ")
                    .append(opportunity.priorityScore == null ? "not calculated" : opportunity.priorityScore.toPlainString())
                    .append(". ").append(opportunity.problemStatement).append("\n");
            uncertainty.addAll(missing(opportunity));
            citations.addAll(citationsFor(opportunity, 2));
        }
        return new Answer(question, text.toString().trim(), false, citations, uncertainty.stream().distinct().toList(), true);
    }

    private Answer why(String question, List<ProductOpportunity> opps) {
        ProductOpportunity match = opps.stream()
                .max(Comparator.comparingInt(item -> overlap(question, item.title + " " + item.problemStatement)))
                .orElse(null);
        if (match == null || overlap(question, match.title) == 0) {
            return new Answer(question, "I could not find an opportunity that matches that question.", false, List.of(),
                    List.of("Try the opportunity title used in this workspace."), true);
        }
        StringBuilder text = new StringBuilder(match.title + " scores "
                + (match.priorityScore == null ? "unscored" : match.priorityScore.toPlainString()) + ".\n");
        text.append(match.problemStatement).append("\n");
        if (match.scoreExplanation != null && match.scoreExplanation.get("factors") instanceof List<?> factors) {
            for (Object factor : factors) {
                if (factor instanceof Map<?, ?> map) {
                    text.append("• ").append(map.get("label")).append(": ").append(map.get("rawDisplay"));
                    if (Boolean.FALSE.equals(map.get("available"))) {
                        text.append(" — excluded");
                    } else {
                        text.append(" — contribution ").append(map.get("contribution"));
                    }
                    text.append("\n");
                }
            }
        }
        text.append("The number is a weighted calculation, not a model opinion.");
        return new Answer(question, text.toString().trim(), false, citationsFor(match, 4), missing(match), true);
    }

    private Answer trending(String question, List<Feedback> all) {
        Instant now = Instant.now();
        Instant recentStart = now.minus(14, ChronoUnit.DAYS);
        Instant priorStart = now.minus(28, ChronoUnit.DAYS);
        List<Feedback> features = all.stream().filter(item -> item.category == FeedbackCategory.FEATURE_REQUEST).toList();
        Map<String, Integer> recent = new LinkedHashMap<>();
        Map<String, Integer> prior = new LinkedHashMap<>();
        List<Citation> citations = new ArrayList<>();
        for (Feedback item : features) {
            String key = item.productArea == null ? "Unspecified area" : item.productArea;
            if (!item.createdAt.isBefore(recentStart)) {
                recent.merge(key, 1, Integer::sum);
                if (citations.size() < 4) citations.add(cite(item));
            } else if (!item.createdAt.isBefore(priorStart)) {
                prior.merge(key, 1, Integer::sum);
            }
        }
        StringBuilder text = new StringBuilder("Feature requests in the last 14 days compared with the 14 days before that:\n");
        boolean any = false;
        for (String key : recent.keySet()) {
            int nowCount = recent.getOrDefault(key, 0);
            int thenCount = prior.getOrDefault(key, 0);
            if (nowCount > thenCount) {
                any = true;
                text.append("• ").append(key).append(" rose from ").append(thenCount).append(" to ").append(nowCount).append(".\n");
            }
        }
        if (!any) {
            text.append("No feature area increased versus the previous two weeks.");
        }
        return new Answer(question, text.toString().trim(), false, citations,
                List.of("This comparison uses submission dates only. It is not a forecast."), true);
    }

    private Answer unaddressed(String question, List<Feedback> all, List<ProductOpportunity> opps) {
        java.util.Set<UUID> covered = new java.util.HashSet<>();
        for (ProductOpportunity opportunity : opps) {
            if (opportunity.status == RoadmapStatus.DECLINED) continue;
            links.findById_OpportunityId(opportunity.id).forEach(link -> covered.add(link.id.feedbackId));
        }
        List<Feedback> open = all.stream()
                .filter(item -> item.category == FeedbackCategory.FEATURE_REQUEST || item.category == FeedbackCategory.IMPROVEMENT)
                .filter(item -> !covered.contains(item.id))
                .toList();
        if (open.isEmpty()) {
            return new Answer(question, "Every stored feature request or improvement is already linked to an opportunity that was not declined.",
                    false, List.of(), List.of(), true);
        }
        return rankedAnswer(question, "These requests are not linked to an active opportunity:", group(open),
                "Nothing unaddressed was found.", List.of("Declined opportunities do not count as addressed."));
    }

    private Answer general(String question, List<Feedback> all, List<ProductOpportunity> opps) {
        String text = "This workspace has " + all.size() + " feedback submissions from "
                + CustomerCounter.distinct(all.stream().map(item -> item.customerId).toList())
                + " distinct customers and " + opps.size() + " opportunities. Ask about complaints, requested features, priority, a specific opportunity, recent increases, or requests that are not on an opportunity.";
        List<Citation> citations = all.stream().sorted(Comparator.comparing((Feedback item) -> item.createdAt).reversed()).limit(3).map(this::cite).toList();
        return new Answer(question, text, false, citations, List.of("I only use records stored in this workspace."), true);
    }

    private Answer rankedAnswer(String question, String intro, Map<String, List<Feedback>> groups, String empty, List<String> uncertainty) {
        if (groups.isEmpty()) {
            return new Answer(question, empty, false, List.of(), uncertainty, true);
        }
        StringBuilder text = new StringBuilder(intro).append("\n");
        List<Citation> citations = new ArrayList<>();
        groups.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, List<Feedback>> entry) ->
                        CustomerCounter.distinct(entry.getValue().stream().map(item -> item.customerId).toList())).reversed())
                .limit(5)
                .forEach(entry -> {
                    int people = CustomerCounter.distinct(entry.getValue().stream().map(item -> item.customerId).toList());
                    text.append("• ").append(entry.getKey()).append(" — ").append(people).append(" distinct ")
                            .append(people == 1 ? "customer" : "customers").append(", ").append(entry.getValue().size()).append(" submissions.\n");
                    citations.add(cite(entry.getValue().get(0)));
                });
        return new Answer(question, text.toString().trim(), false, citations, uncertainty, true);
    }

    private Map<String, List<Feedback>> group(List<Feedback> rows) {
        Map<String, List<Feedback>> groups = new LinkedHashMap<>();
        for (Feedback item : rows) {
            String key = item.productArea == null || item.productArea.isBlank() ? item.title : item.productArea;
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(item);
        }
        return groups;
    }

    private List<Citation> citationsFor(ProductOpportunity opportunity, int limit) {
        List<Citation> citations = new ArrayList<>();
        for (var link : links.findById_OpportunityId(opportunity.id)) {
            if (citations.size() >= limit) break;
            feedback.findById(link.id.feedbackId).ifPresent(item -> citations.add(cite(item)));
        }
        return citations;
    }

    private Citation cite(Feedback item) {
        String name = item.customerId == null ? "Unknown customer" : customers.findById(item.customerId).map(customer -> customer.name).orElse("Unknown customer");
        return new Citation(item.id, item.title, name, UntrustedText.quote(item.body, 160));
    }

    private List<String> missing(ProductOpportunity opportunity) {
        List<String> missing = new ArrayList<>();
        if (opportunity.businessImpact == null) missing.add("Business impact is blank for " + opportunity.title + ".");
        if (opportunity.effort == null) missing.add("Effort is not estimated for " + opportunity.title + ".");
        if (opportunity.strategicAlignment == null) missing.add("Strategic alignment is not set for " + opportunity.title + ".");
        return missing;
    }

    private int overlap(String question, String text) {
        int score = 0;
        for (String token : FeatureTokens(question)) {
            if (text.toLowerCase(Locale.ROOT).contains(token)) score++;
        }
        return score;
    }

    private List<String> FeatureTokens(String question) {
        List<String> tokens = new ArrayList<>();
        for (String part : question.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (part.length() > 3) tokens.add(part);
        }
        return tokens;
    }

    private Intent intent(String question) {
        if (question.contains("haven't") || question.contains("have not") || question.contains("unaddressed") || question.contains("not addressed")) {
            return Intent.UNADDRESSED;
        }
        if (question.contains("increas") || question.contains("recent") || question.contains("trend")) return Intent.TRENDING;
        if (question.contains("why")) return Intent.WHY;
        if (question.contains("priorit") || question.contains("next quarter") || question.contains("what should")) return Intent.PRIORITIZE;
        if (question.contains("complaint") || question.contains("problem") || question.contains("bug")) return Intent.COMPLAINTS;
        if (question.contains("feature") || question.contains("requested") || question.contains("asking for")) return Intent.FEATURES;
        return Intent.GENERAL;
    }

    private enum Intent { COMPLAINTS, FEATURES, PRIORITIZE, WHY, TRENDING, UNADDRESSED, GENERAL }

    public record Citation(UUID feedbackId, String title, String customerName, String excerpt) {}
    public record Answer(String question, String answer, boolean liveModel, List<Citation> citations, List<String> uncertainty, boolean demo) {}
}
