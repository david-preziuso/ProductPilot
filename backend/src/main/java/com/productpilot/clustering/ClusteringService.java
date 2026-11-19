package com.productpilot.clustering;

import com.productpilot.audit.AuditService;
import com.productpilot.common.ApiException;
import com.productpilot.domain.Domain.LinkSource;
import com.productpilot.domain.Domain.ThemeStatus;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.FeedbackTheme;
import com.productpilot.persistence.Entities.ThemeFeedbackLink;
import com.productpilot.persistence.Entities.ThemeLinkId;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.FeedbackThemeRepository;
import com.productpilot.persistence.ThemeFeedbackLinkRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ClusteringService {
    public static final double LINK_THRESHOLD = 0.55;
    public static final double CLUSTER_THRESHOLD = 0.58;

    private final WorkspaceAccess access;
    private final EmbeddingService embeddings;
    private final FeedbackRepository feedback;
    private final FeedbackThemeRepository themes;
    private final ThemeFeedbackLinkRepository links;
    private final AuditService audit;

    public ClusteringService(WorkspaceAccess access, EmbeddingService embeddings, FeedbackRepository feedback,
                             FeedbackThemeRepository themes, ThemeFeedbackLinkRepository links, AuditService audit) {
        this.access = access;
        this.embeddings = embeddings;
        this.feedback = feedback;
        this.themes = themes;
        this.links = links;
        this.audit = audit;
    }

    @Transactional
    public void suggest(Feedback item) {
        List<EmbeddingService.Neighbor> neighbors = embeddings.nearest(item.workspaceId, item.id, 8).stream()
                .filter(neighbor -> neighbor.score() >= LINK_THRESHOLD)
                .toList();
        if (neighbors.isEmpty()) {
            return;
        }
        FeedbackTheme existing = null;
        for (EmbeddingService.Neighbor neighbor : neighbors) {
            existing = themesFor(neighbor.feedbackId()).stream()
                    .max(Comparator.comparing(theme -> theme.status == ThemeStatus.CONFIRMED))
                    .orElse(null);
            if (existing != null) {
                break;
            }
        }
        if (existing != null) {
            link(existing.id, item.id, neighbors.get(0).score(), LinkSource.SUGGESTED);
            return;
        }
        if (neighbors.get(0).score() < CLUSTER_THRESHOLD) {
            return;
        }
        FeedbackTheme theme = newTheme(item.workspaceId, clip(item.title, 200),
                "Similar wording to existing feedback. This is a suggestion until someone confirms the theme.",
                ThemeStatus.SUGGESTED);
        link(theme.id, item.id, 1.0, LinkSource.SUGGESTED);
        link(theme.id, neighbors.get(0).feedbackId(), neighbors.get(0).score(), LinkSource.SUGGESTED);
    }

    @Transactional
    public List<ThemeView> refresh(UUID workspaceId) {
        access.requireMember(workspaceId);
        List<EmbeddingService.StoredVector> stored = embeddings.loadAll(workspaceId);
        if (stored.isEmpty()) {
            return list(workspaceId);
        }
        String model = stored.stream()
                .collect(java.util.stream.Collectors.groupingBy(EmbeddingService.StoredVector::model, java.util.stream.Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(stored.get(0).model());
        List<EmbeddingService.StoredVector> same = stored.stream().filter(row -> row.model().equals(model)).toList();
        float[][] vectors = new float[same.size()][];
        for (int i = 0; i < same.size(); i++) {
            vectors[i] = same.get(i).vector();
        }
        for (Set<Integer> cluster : FeedbackGrouper.cluster(vectors, CLUSTER_THRESHOLD)) {
            List<UUID> ids = cluster.stream().map(index -> same.get(index).feedbackId()).toList();
            FeedbackTheme shared = sharedTheme(ids);
            if (shared == null) {
                Feedback sample = feedback.findById(ids.get(0)).orElse(null);
                shared = newTheme(workspaceId, sample == null ? "Related feedback" : clip(sample.title, 200),
                        "Suggested from similar wording across " + ids.size() + " submissions. Nothing was merged automatically.",
                        ThemeStatus.SUGGESTED);
            }
            for (UUID id : ids) {
                link(shared.id, id, null, LinkSource.SUGGESTED);
            }
        }
        return list(workspaceId);
    }

    @Transactional(readOnly = true)
    public List<ThemeView> list(UUID workspaceId) {
        access.requireMember(workspaceId);
        return themes.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId).stream().map(this::view).toList();
    }

    @Transactional
    public ThemeView confirm(UUID workspaceId, UUID themeId) {
        access.requireMember(workspaceId);
        FeedbackTheme theme = require(workspaceId, themeId);
        theme.status = ThemeStatus.CONFIRMED;
        links.findById_ThemeId(themeId).forEach(link -> link.linkSource = LinkSource.CONFIRMED);
        audit.record(workspaceId, CurrentUser.get().id(), "THEME_CONFIRMED", "FEEDBACK_THEME", themeId, Map.of("title", theme.title));
        return view(theme);
    }

    @Transactional
    public ThemeView createManual(UUID workspaceId, String title, List<UUID> feedbackIds) {
        access.requireMember(workspaceId);
        if (feedbackIds == null || feedbackIds.size() < 2) {
            throw ApiException.badRequest("validation_error", "Choose at least two feedback items to group.");
        }
        FeedbackTheme theme = newTheme(workspaceId, title.trim(), "Grouped manually by the team.", ThemeStatus.CONFIRMED);
        for (UUID feedbackId : feedbackIds) {
            requireFeedback(workspaceId, feedbackId);
            link(theme.id, feedbackId, null, LinkSource.MANUAL);
        }
        audit.record(workspaceId, CurrentUser.get().id(), "THEME_CREATED", "FEEDBACK_THEME", theme.id, Map.of("title", theme.title));
        return view(theme);
    }

    @Transactional
    public void unlink(UUID workspaceId, UUID themeId, UUID feedbackId) {
        access.requireMember(workspaceId);
        require(workspaceId, themeId);
        links.findById_ThemeId(themeId).stream()
                .filter(link -> link.id.feedbackId.equals(feedbackId))
                .findFirst()
                .ifPresent(links::delete);
        audit.record(workspaceId, CurrentUser.get().id(), "THEME_SPLIT", "FEEDBACK_THEME", themeId, Map.of("feedbackId", feedbackId.toString()));
    }

    @Transactional
    public ThemeView merge(UUID workspaceId, UUID sourceId, UUID targetId) {
        access.requireMember(workspaceId);
        if (sourceId.equals(targetId)) {
            throw ApiException.badRequest("validation_error", "Choose two different themes.");
        }
        FeedbackTheme source = require(workspaceId, sourceId);
        FeedbackTheme target = require(workspaceId, targetId);
        for (ThemeFeedbackLink link : links.findById_ThemeId(sourceId)) {
            link(target.id, link.id.feedbackId, link.similarity, LinkSource.MANUAL);
        }
        links.deleteAll(links.findById_ThemeId(sourceId));
        themes.delete(source);
        audit.record(workspaceId, CurrentUser.get().id(), "THEME_MERGED", "FEEDBACK_THEME", targetId,
                Map.of("sourceTitle", source.title, "targetTitle", target.title));
        return view(target);
    }

    public List<SimilarView> similar(Feedback item) {
        Map<UUID, Feedback> cache = new HashMap<>();
        List<SimilarView> results = new ArrayList<>();
        for (EmbeddingService.Neighbor neighbor : embeddings.nearest(item.workspaceId, item.id, 6)) {
            if (neighbor.score() < 0.4) {
                continue;
            }
            Feedback other = cache.computeIfAbsent(neighbor.feedbackId(), id -> feedback.findByIdAndWorkspaceId(id, item.workspaceId).orElse(null));
            if (other != null) {
                results.add(new SimilarView(other.id, other.title, round(neighbor.score()), "embedding"));
            }
        }
        return results;
    }

    private FeedbackTheme sharedTheme(List<UUID> feedbackIds) {
        Map<UUID, Integer> counts = new HashMap<>();
        for (UUID feedbackId : feedbackIds) {
            for (ThemeFeedbackLink link : links.findById_FeedbackId(feedbackId)) {
                counts.merge(link.id.themeId, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .filter(entry -> entry.getValue() >= 2)
                .max(Map.Entry.comparingByValue())
                .flatMap(entry -> themes.findById(entry.getKey()))
                .orElse(null);
    }

    private List<FeedbackTheme> themesFor(UUID feedbackId) {
        List<FeedbackTheme> found = new ArrayList<>();
        for (ThemeFeedbackLink link : links.findById_FeedbackId(feedbackId)) {
            themes.findById(link.id.themeId).ifPresent(found::add);
        }
        return found;
    }

    private void link(UUID themeId, UUID feedbackId, Double similarity, LinkSource source) {
        ThemeLinkId id = new ThemeLinkId(themeId, feedbackId);
        if (links.existsById(id)) {
            return;
        }
        ThemeFeedbackLink link = new ThemeFeedbackLink();
        link.id = id;
        link.similarity = similarity;
        link.linkSource = source;
        link.createdAt = Instant.now();
        links.save(link);
    }

    private FeedbackTheme newTheme(UUID workspaceId, String title, String summary, ThemeStatus status) {
        FeedbackTheme theme = new FeedbackTheme();
        theme.workspaceId = workspaceId;
        theme.title = title;
        theme.summary = summary;
        theme.status = status;
        return themes.save(theme);
    }

    private FeedbackTheme require(UUID workspaceId, UUID themeId) {
        return themes.findByIdAndWorkspaceId(themeId, workspaceId).orElseThrow(() -> ApiException.notFound("Theme not found."));
    }

    private void requireFeedback(UUID workspaceId, UUID feedbackId) {
        feedback.findByIdAndWorkspaceId(feedbackId, workspaceId).orElseThrow(() -> ApiException.notFound("Feedback not found."));
    }

    private ThemeView view(FeedbackTheme theme) {
        List<ThemeFeedbackLink> themeLinks = links.findById_ThemeId(theme.id);
        Set<UUID> customers = new HashSet<>();
        List<UUID> feedbackIds = new ArrayList<>();
        for (ThemeFeedbackLink link : themeLinks) {
            feedbackIds.add(link.id.feedbackId);
            feedback.findById(link.id.feedbackId).ifPresent(item -> {
                if (item.customerId != null) {
                    customers.add(item.customerId);
                }
            });
        }
        return new ThemeView(theme.id, theme.title, theme.summary, theme.status.name(), feedbackIds.size(), customers.size(), feedbackIds);
    }

    private static String clip(String value, int max) {
        if (value == null) return "Related feedback";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record ThemeView(UUID id, String title, String summary, String status, int feedbackCount, int distinctCustomers, List<UUID> feedbackIds) {}
    public record SimilarView(UUID feedbackId, String title, double score, String basis) {}
    public record ThemeRequest(String title, List<UUID> feedbackIds) {}
    public record MergeRequest(UUID sourceId, UUID targetId) {}
}
