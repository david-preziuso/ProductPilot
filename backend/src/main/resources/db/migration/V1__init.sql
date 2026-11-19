CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE workspaces (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    slug VARCHAR(80) NOT NULL UNIQUE,
    demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE workspace_members (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (workspace_id, user_id)
);

CREATE INDEX idx_workspace_members_user ON workspace_members (user_id);

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    public_id VARCHAR(64) NOT NULL UNIQUE,
    allowed_domains TEXT NOT NULL DEFAULT '',
    accent_color VARCHAR(20) NOT NULL DEFAULT '#1f6f54',
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_projects_workspace ON projects (workspace_id);

CREATE TABLE customer_organizations (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    domain VARCHAR(160),
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (workspace_id, name)
);

CREATE INDEX idx_customer_orgs_workspace ON customer_organizations (workspace_id);

CREATE TABLE customers (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    organization_id UUID REFERENCES customer_organizations (id) ON DELETE SET NULL,
    name VARCHAR(160) NOT NULL,
    email VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX uq_customers_workspace_email ON customers (workspace_id, email) WHERE email IS NOT NULL;
CREATE INDEX idx_customers_workspace ON customers (workspace_id);

CREATE TABLE feedback (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    project_id UUID REFERENCES projects (id) ON DELETE SET NULL,
    customer_id UUID REFERENCES customers (id) ON DELETE SET NULL,
    source VARCHAR(32) NOT NULL,
    submitter_type VARCHAR(32),
    title VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    product_area VARCHAR(120),
    status VARCHAR(32) NOT NULL,
    priority VARCHAR(16),
    category VARCHAR(32),
    category_locked BOOLEAN NOT NULL DEFAULT FALSE,
    assigned_to UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_feedback_workspace_created ON feedback (workspace_id, created_at DESC);
CREATE INDEX idx_feedback_customer ON feedback (workspace_id, customer_id);
CREATE INDEX idx_feedback_status ON feedback (workspace_id, status);
CREATE INDEX idx_feedback_category ON feedback (workspace_id, category);

CREATE TABLE support_tickets (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    feedback_id UUID REFERENCES feedback (id) ON DELETE SET NULL,
    customer_id UUID REFERENCES customers (id) ON DELETE SET NULL,
    subject VARCHAR(200) NOT NULL,
    status VARCHAR(32) NOT NULL,
    priority VARCHAR(16) NOT NULL,
    assigned_to UUID REFERENCES users (id) ON DELETE SET NULL,
    resolution_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_tickets_workspace ON support_tickets (workspace_id, created_at DESC);
CREATE INDEX idx_tickets_feedback ON support_tickets (feedback_id);

CREATE TABLE ticket_messages (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    ticket_id UUID NOT NULL REFERENCES support_tickets (id) ON DELETE CASCADE,
    direction VARCHAR(16) NOT NULL,
    sender_email VARCHAR(255),
    sender_name VARCHAR(160),
    subject VARCHAR(300),
    body TEXT NOT NULL,
    external_message_id VARCHAR(255),
    thread_id VARCHAR(255),
    received_at TIMESTAMPTZ,
    attachment_metadata JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX uq_ticket_messages_external
    ON ticket_messages (workspace_id, external_message_id)
    WHERE external_message_id IS NOT NULL;
CREATE INDEX idx_ticket_messages_thread ON ticket_messages (workspace_id, thread_id);
CREATE INDEX idx_ticket_messages_ticket ON ticket_messages (ticket_id, created_at);

CREATE TABLE ticket_notes (
    id UUID PRIMARY KEY,
    ticket_id UUID NOT NULL REFERENCES support_tickets (id) ON DELETE CASCADE,
    author_id UUID REFERENCES users (id) ON DELETE SET NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_ticket_notes_ticket ON ticket_notes (ticket_id, created_at);

CREATE TABLE feedback_embeddings (
    id UUID PRIMARY KEY,
    feedback_id UUID NOT NULL UNIQUE REFERENCES feedback (id) ON DELETE CASCADE,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    model VARCHAR(80) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    embedding vector(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_feedback_embeddings_workspace ON feedback_embeddings (workspace_id);
CREATE INDEX idx_feedback_embeddings_cosine
    ON feedback_embeddings USING hnsw (embedding vector_cosine_ops);

CREATE TABLE feedback_themes (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    summary TEXT,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_feedback_themes_workspace ON feedback_themes (workspace_id, status);

CREATE TABLE theme_feedback_links (
    theme_id UUID NOT NULL REFERENCES feedback_themes (id) ON DELETE CASCADE,
    feedback_id UUID NOT NULL REFERENCES feedback (id) ON DELETE CASCADE,
    similarity DOUBLE PRECISION,
    link_source VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (theme_id, feedback_id)
);

CREATE INDEX idx_theme_feedback_feedback ON theme_feedback_links (feedback_id);

CREATE TABLE product_opportunities (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    problem_statement TEXT NOT NULL,
    description TEXT,
    urgency INTEGER,
    strategic_alignment INTEGER,
    business_impact INTEGER,
    effort INTEGER,
    priority_score NUMERIC(6, 2),
    score_explanation JSONB,
    owner_id UUID REFERENCES users (id) ON DELETE SET NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_opportunities_workspace ON product_opportunities (workspace_id, priority_score DESC);

CREATE TABLE opportunity_feedback_links (
    opportunity_id UUID NOT NULL REFERENCES product_opportunities (id) ON DELETE CASCADE,
    feedback_id UUID NOT NULL REFERENCES feedback (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (opportunity_id, feedback_id)
);

CREATE INDEX idx_opportunity_feedback_feedback ON opportunity_feedback_links (feedback_id);

CREATE TABLE roadmap_items (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    opportunity_id UUID NOT NULL UNIQUE REFERENCES product_opportunities (id) ON DELETE CASCADE,
    status VARCHAR(32) NOT NULL,
    position INTEGER NOT NULL,
    owner_id UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_roadmap_workspace_status ON roadmap_items (workspace_id, status, position);

CREATE TABLE roadmap_history (
    id UUID PRIMARY KEY,
    roadmap_item_id UUID NOT NULL REFERENCES roadmap_items (id) ON DELETE CASCADE,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    from_position INTEGER,
    to_position INTEGER,
    actor_id UUID REFERENCES users (id) ON DELETE SET NULL,
    note TEXT,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_roadmap_history_item ON roadmap_history (roadmap_item_id, created_at);

CREATE TABLE priority_weights (
    workspace_id UUID PRIMARY KEY REFERENCES workspaces (id) ON DELETE CASCADE,
    customers_weight INTEGER NOT NULL,
    frequency_weight INTEGER NOT NULL,
    urgency_weight INTEGER NOT NULL,
    alignment_weight INTEGER NOT NULL,
    impact_weight INTEGER NOT NULL,
    effort_weight INTEGER NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE product_requirements (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    opportunity_id UUID NOT NULL REFERENCES product_opportunities (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    status VARCHAR(32) NOT NULL,
    current_version INTEGER NOT NULL,
    content JSONB NOT NULL,
    created_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_prd_workspace ON product_requirements (workspace_id, updated_at DESC);
CREATE INDEX idx_prd_opportunity ON product_requirements (opportunity_id);

CREATE TABLE prd_versions (
    id UUID PRIMARY KEY,
    prd_id UUID NOT NULL REFERENCES product_requirements (id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    content JSONB NOT NULL,
    change_summary VARCHAR(400),
    created_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (prd_id, version_number)
);

CREATE TABLE generated_tickets (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    prd_id UUID NOT NULL REFERENCES product_requirements (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    requirements TEXT NOT NULL,
    acceptance_criteria TEXT NOT NULL,
    dependencies TEXT,
    test_cases TEXT,
    status VARCHAR(32) NOT NULL,
    github_issue_number INTEGER,
    github_issue_url VARCHAR(500),
    demo_issue BOOLEAN NOT NULL DEFAULT FALSE,
    approved_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_generated_tickets_prd ON generated_tickets (prd_id, created_at);

CREATE TABLE integration_connections (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    demo_mode BOOLEAN NOT NULL,
    config JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (workspace_id, provider)
);

CREATE TABLE ai_analysis_results (
    id UUID PRIMARY KEY,
    feedback_id UUID NOT NULL UNIQUE REFERENCES feedback (id) ON DELETE CASCADE,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL,
    model VARCHAR(80) NOT NULL,
    category VARCHAR(32) NOT NULL,
    summary VARCHAR(400) NOT NULL,
    problem TEXT NOT NULL,
    product_area VARCHAR(120),
    urgency VARCHAR(16),
    sentiment VARCHAR(16),
    labels JSONB NOT NULL DEFAULT '[]'::jsonb,
    duplicate_candidates JSONB NOT NULL DEFAULT '[]'::jsonb,
    supporting_text TEXT,
    confidence NUMERIC(4, 3) NOT NULL,
    raw_json JSONB,
    user_corrected BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_ai_analysis_workspace ON ai_analysis_results (workspace_id);

CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    workspace_id UUID,
    actor_id UUID REFERENCES users (id) ON DELETE SET NULL,
    action VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id UUID,
    metadata JSONB,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_audit_workspace_entity ON audit_events (workspace_id, entity_type, entity_id, created_at DESC);
CREATE INDEX idx_audit_workspace_created ON audit_events (workspace_id, created_at DESC);
