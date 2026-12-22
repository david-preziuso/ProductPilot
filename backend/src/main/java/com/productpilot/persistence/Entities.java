package com.productpilot.persistence;

import com.productpilot.domain.Domain.AiProvider;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.FeedbackSource;
import com.productpilot.domain.Domain.FeedbackStatus;
import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.domain.Domain.LinkSource;
import com.productpilot.domain.Domain.MemberRole;
import com.productpilot.domain.Domain.MessageDirection;
import com.productpilot.domain.Domain.PrdStatus;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.RoadmapStatus;
import com.productpilot.domain.Domain.Sentiment;
import com.productpilot.domain.Domain.SubmitterType;
import com.productpilot.domain.Domain.ThemeStatus;
import com.productpilot.domain.Domain.TicketDraftStatus;
import com.productpilot.domain.Domain.TicketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class Entities {
    private Entities() {}

    @MappedSuperclass
    public static abstract class Identified {
        @Id
        public UUID id;

        @Column(nullable = false)
        public Instant createdAt;

        @PrePersist
        public void onCreate() {
            if (id == null) {
                id = UUID.randomUUID();
            }
            if (createdAt == null) {
                createdAt = Instant.now();
            }
            if (this instanceof Mutable mutable && mutable.updatedAt == null) {
                mutable.updatedAt = createdAt;
            }
        }
    }

    @MappedSuperclass
    public static abstract class Mutable extends Identified {
        @Column(nullable = false)
        public Instant updatedAt;

        @PreUpdate
        public void onUpdate() {
            updatedAt = Instant.now();
        }
    }

    @Entity
    @Table(name = "users")
    public static class UserAccount extends Mutable {
        @Column(nullable = false, unique = true, length = 255)
        public String email;
        @Column(name = "password_hash", nullable = false, length = 255)
        public String passwordHash;
        @Column(name = "full_name", nullable = false, length = 120)
        public String fullName;
    }

    @Entity
    @Table(name = "workspaces")
    public static class Workspace extends Identified {
        @Column(nullable = false, length = 160)
        public String name;
        @Column(nullable = false, unique = true, length = 80)
        public String slug;
        @Column(nullable = false)
        public boolean demo;
    }

    @Entity
    @Table(name = "workspace_members")
    public static class WorkspaceMember extends Identified {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "user_id", nullable = false)
        public UUID userId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 20)
        public MemberRole role;
    }

    @Entity
    @Table(name = "projects")
    public static class Project extends Identified {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(nullable = false, length = 160)
        public String name;
        @Column(name = "public_id", nullable = false, unique = true, length = 64)
        public String publicId;
        @Column(name = "allowed_domains", nullable = false, columnDefinition = "text")
        public String allowedDomains = "";
        @Column(name = "accent_color", nullable = false, length = 20)
        public String accentColor = "#1f6f54";
    }

    @Entity
    @Table(name = "customer_organizations")
    public static class CustomerOrganization extends Identified {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(nullable = false, length = 160)
        public String name;
        @Column(length = 160)
        public String domain;
    }

    @Entity
    @Table(name = "customers")
    public static class Customer extends Identified {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "organization_id")
        public UUID organizationId;
        @Column(nullable = false, length = 160)
        public String name;
        @Column(length = 255)
        public String email;
    }

    @Entity
    @Table(name = "feedback")
    public static class Feedback extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "project_id")
        public UUID projectId;
        @Column(name = "customer_id")
        public UUID customerId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public FeedbackSource source;
        @Enumerated(EnumType.STRING)
        @Column(name = "submitter_type", length = 32)
        public SubmitterType submitterType;
        @Column(nullable = false, length = 200)
        public String title;
        @Column(nullable = false, columnDefinition = "text")
        public String body;
        @Column(name = "product_area", length = 120)
        public String productArea;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public FeedbackStatus status = FeedbackStatus.NEW;
        @Enumerated(EnumType.STRING)
        @Column(length = 16)
        public PriorityLevel priority;
        @Enumerated(EnumType.STRING)
        @Column(length = 32)
        public FeedbackCategory category;
        @Column(name = "category_locked", nullable = false)
        public boolean categoryLocked;
        @Column(name = "assigned_to")
        public UUID assignedTo;
    }

    @Entity
    @Table(name = "support_tickets")
    public static class SupportTicket extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "feedback_id")
        public UUID feedbackId;
        @Column(name = "customer_id")
        public UUID customerId;
        @Column(nullable = false, length = 200)
        public String subject;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public TicketStatus status = TicketStatus.OPEN;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 16)
        public PriorityLevel priority = PriorityLevel.MEDIUM;
        @Column(name = "assigned_to")
        public UUID assignedTo;
        @Column(name = "resolution_notes", columnDefinition = "text")
        public String resolutionNotes;
    }

    @Entity
    @Table(name = "ticket_messages")
    public static class TicketMessage extends Identified {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "ticket_id", nullable = false)
        public UUID ticketId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 16)
        public MessageDirection direction;
        @Column(name = "sender_email", length = 255)
        public String senderEmail;
        @Column(name = "sender_name", length = 160)
        public String senderName;
        @Column(length = 300)
        public String subject;
        @Column(nullable = false, columnDefinition = "text")
        public String body;
        @Column(name = "external_message_id", length = 255)
        public String externalMessageId;
        @Column(name = "thread_id", length = 255)
        public String threadId;
        @Column(name = "received_at")
        public Instant receivedAt;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "attachment_metadata", nullable = false, columnDefinition = "jsonb")
        public List<Map<String, Object>> attachmentMetadata = new ArrayList<>();
    }

    @Entity
    @Table(name = "ticket_notes")
    public static class TicketNote extends Identified {
        @Column(name = "ticket_id", nullable = false)
        public UUID ticketId;
        @Column(name = "author_id")
        public UUID authorId;
        @Column(nullable = false, columnDefinition = "text")
        public String body;
    }

    @Entity
    @Table(name = "feedback_themes")
    public static class FeedbackTheme extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(nullable = false, length = 200)
        public String title;
        @Column(columnDefinition = "text")
        public String summary;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public ThemeStatus status = ThemeStatus.SUGGESTED;
    }

    @Embeddable
    public static class ThemeLinkId implements Serializable {
        @Column(name = "theme_id")
        public UUID themeId;
        @Column(name = "feedback_id")
        public UUID feedbackId;

        public ThemeLinkId() {}

        public ThemeLinkId(UUID themeId, UUID feedbackId) {
            this.themeId = themeId;
            this.feedbackId = feedbackId;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof ThemeLinkId that)) return false;
            return Objects.equals(themeId, that.themeId) && Objects.equals(feedbackId, that.feedbackId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(themeId, feedbackId);
        }
    }

    @Entity
    @Table(name = "theme_feedback_links")
    public static class ThemeFeedbackLink {
        @EmbeddedId
        public ThemeLinkId id;
        public Double similarity;
        @Enumerated(EnumType.STRING)
        @Column(name = "link_source", nullable = false, length = 32)
        public LinkSource linkSource;
        @Column(name = "created_at", nullable = false)
        public Instant createdAt = Instant.now();
    }

    @Entity
    @Table(name = "product_opportunities")
    public static class ProductOpportunity extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(nullable = false, length = 200)
        public String title;
        @Column(name = "problem_statement", nullable = false, columnDefinition = "text")
        public String problemStatement;
        @Column(columnDefinition = "text")
        public String description;
        public Integer urgency;
        @Column(name = "strategic_alignment")
        public Integer strategicAlignment;
        @Column(name = "business_impact")
        public Integer businessImpact;
        public Integer effort;
        @Column(name = "priority_score", precision = 6, scale = 2)
        public BigDecimal priorityScore;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "score_explanation", columnDefinition = "jsonb")
        public Map<String, Object> scoreExplanation = new LinkedHashMap<>();
        @Column(name = "owner_id")
        public UUID ownerId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public RoadmapStatus status = RoadmapStatus.UNDER_CONSIDERATION;
    }

    @Embeddable
    public static class OpportunityLinkId implements Serializable {
        @Column(name = "opportunity_id")
        public UUID opportunityId;
        @Column(name = "feedback_id")
        public UUID feedbackId;

        public OpportunityLinkId() {}

        public OpportunityLinkId(UUID opportunityId, UUID feedbackId) {
            this.opportunityId = opportunityId;
            this.feedbackId = feedbackId;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof OpportunityLinkId that)) return false;
            return Objects.equals(opportunityId, that.opportunityId) && Objects.equals(feedbackId, that.feedbackId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(opportunityId, feedbackId);
        }
    }

    @Entity
    @Table(name = "opportunity_feedback_links")
    public static class OpportunityFeedbackLink {
        @EmbeddedId
        public OpportunityLinkId id;
        @Column(name = "created_at", nullable = false)
        public Instant createdAt = Instant.now();
    }

    @Entity
    @Table(name = "roadmap_items")
    public static class RoadmapItem extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "opportunity_id", nullable = false, unique = true)
        public UUID opportunityId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public RoadmapStatus status = RoadmapStatus.UNDER_CONSIDERATION;
        @Column(nullable = false)
        public int position;
        @Column(name = "owner_id")
        public UUID ownerId;
    }

    @Entity
    @Table(name = "roadmap_history")
    public static class RoadmapHistory extends Identified {
        @Column(name = "roadmap_item_id", nullable = false)
        public UUID roadmapItemId;
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Enumerated(EnumType.STRING)
        @Column(name = "from_status", length = 32)
        public RoadmapStatus fromStatus;
        @Enumerated(EnumType.STRING)
        @Column(name = "to_status", nullable = false, length = 32)
        public RoadmapStatus toStatus;
        @Column(name = "from_position")
        public Integer fromPosition;
        @Column(name = "to_position")
        public Integer toPosition;
        @Column(name = "actor_id")
        public UUID actorId;
        @Column(columnDefinition = "text")
        public String note;
    }

    @Entity
    @Table(name = "priority_weights")
    public static class PriorityWeight {
        @Id
        @Column(name = "workspace_id")
        public UUID workspaceId;
        @Column(name = "customers_weight", nullable = false)
        public int customersWeight = 25;
        @Column(name = "frequency_weight", nullable = false)
        public int frequencyWeight = 20;
        @Column(name = "urgency_weight", nullable = false)
        public int urgencyWeight = 20;
        @Column(name = "alignment_weight", nullable = false)
        public int alignmentWeight = 15;
        @Column(name = "impact_weight", nullable = false)
        public int impactWeight = 10;
        @Column(name = "effort_weight", nullable = false)
        public int effortWeight = 10;
        @Column(name = "updated_at", nullable = false)
        public Instant updatedAt = Instant.now();
    }

    @Entity
    @Table(name = "product_requirements")
    public static class ProductRequirement extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "opportunity_id", nullable = false)
        public UUID opportunityId;
        @Column(nullable = false, length = 200)
        public String title;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public PrdStatus status = PrdStatus.DRAFT;
        @Column(name = "current_version", nullable = false)
        public int currentVersion = 1;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(nullable = false, columnDefinition = "jsonb")
        public Map<String, Object> content = new LinkedHashMap<>();
        @Column(name = "created_by")
        public UUID createdBy;
    }

    @Entity
    @Table(name = "prd_versions")
    public static class PrdVersion extends Identified {
        @Column(name = "prd_id", nullable = false)
        public UUID prdId;
        @Column(name = "version_number", nullable = false)
        public int versionNumber;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(nullable = false, columnDefinition = "jsonb")
        public Map<String, Object> content = new LinkedHashMap<>();
        @Column(name = "change_summary", length = 400)
        public String changeSummary;
        @Column(name = "created_by")
        public UUID createdBy;
    }

    @Entity
    @Table(name = "generated_tickets")
    public static class GeneratedTicket extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Column(name = "prd_id", nullable = false)
        public UUID prdId;
        @Column(name = "prd_version", updatable = false)
        public Integer prdVersion;
        @Column(nullable = false, length = 200)
        public String title;
        @Column(nullable = false, columnDefinition = "text")
        public String description;
        @Column(nullable = false, columnDefinition = "text")
        public String requirements;
        @Column(name = "acceptance_criteria", nullable = false, columnDefinition = "text")
        public String acceptanceCriteria;
        @Column(columnDefinition = "text")
        public String dependencies;
        @Column(name = "test_cases", columnDefinition = "text")
        public String testCases;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public TicketDraftStatus status = TicketDraftStatus.DRAFT;
        @Column(name = "github_issue_number")
        public Integer githubIssueNumber;
        @Column(name = "github_issue_url", length = 500)
        public String githubIssueUrl;
        /** GITHUB or JIRA once published. */
        @Column(name = "issue_tracker", length = 16)
        public String issueTracker;
        /** e.g. "#42" for GitHub or "ENG-42" for Jira. */
        @Column(name = "external_issue_key", length = 64)
        public String externalIssueKey;
        @Column(name = "external_issue_url", length = 500)
        public String externalIssueUrl;
        @Column(name = "demo_issue", nullable = false)
        public boolean demoIssue;
        @Column(name = "approved_by")
        public UUID approvedBy;
    }

    @Entity
    @Table(name = "integration_connections")
    public static class IntegrationConnection extends Mutable {
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public IntegrationProvider provider;
        @Column(nullable = false, length = 32)
        public String status;
        @Column(name = "demo_mode", nullable = false)
        public boolean demoMode;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(nullable = false, columnDefinition = "jsonb")
        public Map<String, Object> config = new LinkedHashMap<>();
    }

    @Entity
    @Table(name = "ai_analysis_results")
    public static class AiAnalysis extends Mutable {
        @Column(name = "feedback_id", nullable = false, unique = true)
        public UUID feedbackId;
        @Column(name = "workspace_id", nullable = false)
        public UUID workspaceId;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public AiProvider provider;
        @Column(nullable = false, length = 80)
        public String model;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 32)
        public FeedbackCategory category;
        @Column(nullable = false, length = 400)
        public String summary;
        @Column(nullable = false, columnDefinition = "text")
        public String problem;
        @Column(name = "product_area", length = 120)
        public String productArea;
        @Enumerated(EnumType.STRING)
        @Column(length = 16)
        public PriorityLevel urgency;
        @Enumerated(EnumType.STRING)
        @Column(length = 16)
        public Sentiment sentiment;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(nullable = false, columnDefinition = "jsonb")
        public List<String> labels = new ArrayList<>();
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "duplicate_candidates", nullable = false, columnDefinition = "jsonb")
        public List<String> duplicateCandidates = new ArrayList<>();
        @Column(name = "supporting_text", columnDefinition = "text")
        public String supportingText;
        @Column(nullable = false, precision = 4, scale = 3)
        public BigDecimal confidence;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "raw_json", columnDefinition = "jsonb")
        public Map<String, Object> rawJson = new LinkedHashMap<>();
        @Column(name = "user_corrected", nullable = false)
        public boolean userCorrected;
    }

    @Entity
    @Table(name = "audit_events")
    public static class AuditEvent extends Identified {
        @Column(name = "workspace_id")
        public UUID workspaceId;
        @Column(name = "actor_id")
        public UUID actorId;
        @Column(nullable = false, length = 64)
        public String action;
        @Column(name = "entity_type", nullable = false, length = 64)
        public String entityType;
        @Column(name = "entity_id")
        public UUID entityId;
        @JdbcTypeCode(SqlTypes.JSON)
        @Column(columnDefinition = "jsonb")
        public Map<String, Object> metadata = new LinkedHashMap<>();
    }
}
