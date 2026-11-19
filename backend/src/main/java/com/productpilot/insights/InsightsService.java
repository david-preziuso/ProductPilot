package com.productpilot.insights;

import com.productpilot.customer.CustomerCounter;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.FeedbackStatus;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.TicketStatus;
import com.productpilot.persistence.CustomerRepository;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.FeedbackTheme;
import com.productpilot.persistence.Entities.SupportTicket;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.FeedbackThemeRepository;
import com.productpilot.persistence.SupportTicketRepository;
import com.productpilot.persistence.ThemeFeedbackLinkRepository;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class InsightsService {
    private static final Set<FeedbackCategory> COMPLAINTS = EnumSet.of(FeedbackCategory.BUG, FeedbackCategory.USABILITY, FeedbackCategory.IMPROVEMENT);
    private static final Set<TicketStatus> OPEN = EnumSet.of(TicketStatus.OPEN, TicketStatus.PENDING, TicketStatus.WAITING_ON_CUSTOMER);

    private final WorkspaceAccess access;
    private final FeedbackRepository feedback;
    private final SupportTicketRepository tickets;
    private final FeedbackThemeRepository themes;
    private final ThemeFeedbackLinkRepository links;
    private final CustomerRepository customers;

    public InsightsService(WorkspaceAccess access, FeedbackRepository feedback, SupportTicketRepository tickets,
                           FeedbackThemeRepository themes, ThemeFeedbackLinkRepository links, CustomerRepository customers) {
        this.access = access;
        this.feedback = feedback;
        this.tickets = tickets;
        this.themes = themes;
        this.links = links;
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public InsightsView build(UUID workspaceId, LocalDate from, LocalDate to, String productArea, UUID customerId,
                              FeedbackCategory category, PriorityLevel priority) {
        access.requireMember(workspaceId);
        Map<UUID, String> themeByFeedback = themeTitles(workspaceId);
        List<Feedback> rows = feedback.findByWorkspaceId(workspaceId).stream()
                .filter(item -> matches(item, from, to, productArea, customerId, category, priority))
                .toList();
        Instant weekStart = LocalDate.now(ZoneOffset.UTC).with(DayOfWeek.MONDAY).atStartOfDay().toInstant(ZoneOffset.UTC);
        int newThisWeek = (int) rows.stream().filter(item -> !item.createdAt.isBefore(weekStart)).count();
        int featureRequests = (int) rows.stream().filter(item -> item.category == FeedbackCategory.FEATURE_REQUEST).count();
        int distinct = CustomerCounter.distinct(rows.stream().map(item -> item.customerId).toList());
        List<Count> byCategory = counts(rows.stream().map(item -> item.category == null ? "UNCLASSIFIED" : item.category.name()).toList());
        List<Count> byStatus = counts(rows.stream().map(item -> item.status.name()).toList());
        List<Ranked> complaints = ranked(rows.stream().filter(item -> item.category != null && COMPLAINTS.contains(item.category)).toList(), themeByFeedback);
        List<Ranked> features = ranked(rows.stream().filter(item -> item.category == FeedbackCategory.FEATURE_REQUEST).toList(), themeByFeedback);
        List<HighPriority> high = rows.stream()
                .filter(item -> (item.priority == PriorityLevel.HIGH || item.priority == PriorityLevel.URGENT)
                        && item.status != FeedbackStatus.RESOLVED && item.status != FeedbackStatus.CLOSED)
                .sorted(Comparator.comparing((Feedback item) -> item.priority).reversed())
                .limit(8)
                .map(item -> new HighPriority(item.id, item.title, item.priority.name(), item.category == null ? null : item.category.name(), customerName(item.customerId)))
                .toList();
        List<TrendPoint> trend = trend(rows);
        List<ThemeCard> themeCards = themes.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId).stream().map(theme -> {
            List<Feedback> linked = links.findById_ThemeId(theme.id).stream()
                    .map(link -> feedback.findById(link.id.feedbackId).orElse(null))
                    .filter(item -> item != null && matches(item, from, to, productArea, customerId, category, priority))
                    .toList();
            return new ThemeCard(theme.id, theme.title, theme.summary, theme.status.name(), linked.size(),
                    CustomerCounter.distinct(linked.stream().map(item -> item.customerId).toList()));
        }).filter(card -> card.feedbackCount() > 0).toList();
        int openTickets = (int) tickets.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream()
                .filter(ticket -> OPEN.contains(ticket.status))
                .filter(ticket -> customerId == null || customerId.equals(ticket.customerId))
                .filter(ticket -> inRange(ticket.createdAt, from, to))
                .filter(ticket -> ticketMatches(ticket, productArea, category, priority))
                .count();
        return new InsightsView(rows.size(), newThisWeek, openTickets, featureRequests, distinct, high.size(),
                byCategory, byStatus, complaints, features, themeCards, trend, high);
    }

    private Map<UUID, String> themeTitles(UUID workspaceId) {
        Map<UUID, String> titles = new HashMap<>();
        for (FeedbackTheme theme : themes.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId)) {
            for (var link : links.findById_ThemeId(theme.id)) {
                titles.putIfAbsent(link.id.feedbackId, theme.title);
            }
        }
        return titles;
    }

    private List<Ranked> ranked(List<Feedback> rows, Map<UUID, String> themes) {
        Map<String, List<Feedback>> groups = new LinkedHashMap<>();
        for (Feedback item : rows) {
            String key = themes.getOrDefault(item.id, item.productArea == null ? "Unspecified area" : item.productArea);
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(item);
        }
        return groups.entrySet().stream()
                .map(entry -> new Ranked(entry.getKey(), entry.getValue().size(),
                        CustomerCounter.distinct(entry.getValue().stream().map(item -> item.customerId).toList()),
                        entry.getValue().get(0).id))
                .sorted(Comparator.comparingInt(Ranked::count).reversed())
                .limit(6)
                .toList();
    }

    private List<TrendPoint> trend(List<Feedback> rows) {
        LocalDate start = LocalDate.now(ZoneOffset.UTC).with(DayOfWeek.MONDAY).minusWeeks(7);
        List<TrendPoint> points = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            LocalDate week = start.plusWeeks(i);
            Instant from = week.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant to = week.plusWeeks(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            int count = (int) rows.stream().filter(item -> !item.createdAt.isBefore(from) && item.createdAt.isBefore(to)).count();
            points.add(new TrendPoint(week.toString(), count));
        }
        return points;
    }

    private boolean ticketMatches(SupportTicket ticket, String productArea, FeedbackCategory category, PriorityLevel priority) {
        boolean areaFiltered = productArea != null && !productArea.isBlank();
        if (!areaFiltered && category == null && priority == null) {
            return true;
        }
        if (ticket.feedbackId == null) {
            return false;
        }
        Feedback item = feedback.findById(ticket.feedbackId).orElse(null);
        if (item == null) {
            return false;
        }
        if (areaFiltered && !productArea.equals(item.productArea)) {
            return false;
        }
        if (category != null && item.category != category) {
            return false;
        }
        return priority == null || item.priority == priority;
    }

    private boolean matches(Feedback item, LocalDate from, LocalDate to, String productArea, UUID customerId,
                            FeedbackCategory category, PriorityLevel priority) {
        if (!inRange(item.createdAt, from, to)) return false;
        if (productArea != null && !productArea.isBlank() && !productArea.equals(item.productArea)) return false;
        if (customerId != null && !customerId.equals(item.customerId)) return false;
        if (category != null && item.category != category) return false;
        return priority == null || item.priority == priority;
    }

    private boolean inRange(Instant created, LocalDate from, LocalDate to) {
        if (from != null && created.isBefore(from.atStartOfDay().toInstant(ZoneOffset.UTC))) return false;
        return to == null || created.isBefore(to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
    }

    private String customerName(UUID id) {
        if (id == null) return null;
        return customers.findById(id).map(customer -> customer.name).orElse(null);
    }

    private List<Count> counts(List<String> values) {
        Map<String, Integer> map = new LinkedHashMap<>();
        values.forEach(value -> map.merge(value, 1, Integer::sum));
        return map.entrySet().stream().map(entry -> new Count(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(Count::count).reversed()).toList();
    }

    public record Count(String key, int count) {}
    public record Ranked(String label, int count, int distinctCustomers, UUID sampleFeedbackId) {}
    public record HighPriority(UUID id, String title, String priority, String category, String customerName) {}
    public record TrendPoint(String weekStart, int count) {}
    public record ThemeCard(UUID id, String title, String summary, String status, int feedbackCount, int distinctCustomers) {}
    public record InsightsView(int totalFeedback, int newThisWeek, int openTickets, int featureRequests, int distinctCustomers,
                               int highPriorityOpen, List<Count> byCategory, List<Count> byStatus, List<Ranked> topComplaints,
                               List<Ranked> topFeatures, List<ThemeCard> themes, List<TrendPoint> trend, List<HighPriority> highPriority) {}
}
