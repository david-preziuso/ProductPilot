package com.productpilot.domain;

public final class Domain {
    private Domain() {}

    public enum MemberRole { OWNER, MEMBER }

    public enum FeedbackSource { WIDGET, EMAIL, MANUAL, SUPPORT_FORM }

    public enum FeedbackStatus { NEW, TRIAGED, IN_PROGRESS, WAITING_ON_CUSTOMER, RESOLVED, CLOSED }

    public enum FeedbackCategory { BUG, FEATURE_REQUEST, USABILITY, SUPPORT_QUESTION, IMPROVEMENT, OTHER }

    public enum SubmitterType { FEATURE_REQUEST, BUG, GENERAL, SUPPORT_QUESTION }

    public enum PriorityLevel { LOW, MEDIUM, HIGH, URGENT }

    public enum TicketStatus { OPEN, PENDING, WAITING_ON_CUSTOMER, RESOLVED, CLOSED }

    public enum RoadmapStatus { UNDER_CONSIDERATION, RESEARCH, PLANNED, IN_DEVELOPMENT, SHIPPED, DECLINED }

    public enum ThemeStatus { SUGGESTED, CONFIRMED }

    public enum LinkSource { SUGGESTED, CONFIRMED, MANUAL }

    public enum PrdStatus { DRAFT, APPROVED }

    public enum TicketDraftStatus { DRAFT, APPROVED, PUBLISHED }

    public enum IntegrationProvider { GITHUB, EMAIL, JIRA }

    public enum AiProvider { OPENAI, DEMO }

    public enum Sentiment { POSITIVE, NEUTRAL, NEGATIVE, MIXED }

    public enum MessageDirection { INBOUND, OUTBOUND, INTERNAL }
}
