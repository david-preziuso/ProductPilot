package com.productpilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private final Jwt jwt = new Jwt();
    private final OpenAi openai = new OpenAi();
    private final Github github = new Github();
    private final Jira jira = new Jira();
    private final Email email = new Email();
    private final Mcp mcp = new Mcp();
    private String corsOrigins = "http://localhost:4200";
    private String publicBaseUrl = "http://localhost:8088";
    private int publicRateLimitPerMinute = 30;
    private boolean demoSeed = true;

    public Jwt getJwt() { return jwt; }
    public OpenAi getOpenai() { return openai; }
    public Github getGithub() { return github; }
    public Jira getJira() { return jira; }
    public Email getEmail() { return email; }
    public Mcp getMcp() { return mcp; }
    public String getCorsOrigins() { return corsOrigins; }
    public void setCorsOrigins(String corsOrigins) { this.corsOrigins = corsOrigins; }
    public String getPublicBaseUrl() { return publicBaseUrl; }
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
    public int getPublicRateLimitPerMinute() { return publicRateLimitPerMinute; }
    public void setPublicRateLimitPerMinute(int publicRateLimitPerMinute) { this.publicRateLimitPerMinute = publicRateLimitPerMinute; }
    public boolean isDemoSeed() { return demoSeed; }
    public void setDemoSeed(boolean demoSeed) { this.demoSeed = demoSeed; }

    public static class Jwt {
        private String secret = "dev-only-change-me-please-use-32-chars-min";
        private int expirationMinutes = 720;
        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public int getExpirationMinutes() { return expirationMinutes; }
        public void setExpirationMinutes(int expirationMinutes) { this.expirationMinutes = expirationMinutes; }
    }

    public static class OpenAi {
        private String apiKey = "";
        private String model = "gpt-4o-mini";
        private String embeddingModel = "text-embedding-3-small";
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public String getEmbeddingModel() { return embeddingModel; }
        public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
        public boolean configured() { return apiKey != null && !apiKey.isBlank(); }
    }

    /**
     * Operator-level Jira Cloud defaults (environment variables). A workspace owner can also connect Jira in
     * Settings; those values win. Uses an Atlassian API token with basic auth, which is free on every Jira plan.
     */
    public static class Jira {
        private String baseUrl = "";
        private String email = "";
        private String apiToken = "";
        private String projectKey = "";
        private String issueType = "Task";
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getApiToken() { return apiToken; }
        public void setApiToken(String apiToken) { this.apiToken = apiToken; }
        public String getProjectKey() { return projectKey; }
        public void setProjectKey(String projectKey) { this.projectKey = projectKey; }
        public String getIssueType() { return issueType; }
        public void setIssueType(String issueType) { this.issueType = issueType; }
        public boolean configured() {
            return notBlank(baseUrl) && notBlank(email) && notBlank(apiToken) && notBlank(projectKey);
        }
        private static boolean notBlank(String value) { return value != null && !value.isBlank(); }
    }

    public static class Github {
        private String token = "";
        private String repo = "";
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "http://localhost:8088/api/integrations/github/callback";
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public String getRepo() { return repo; }
        public void setRepo(String repo) { this.repo = repo; }
        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getClientSecret() { return clientSecret; }
        public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
        public String getRedirectUri() { return redirectUri; }
        public void setRedirectUri(String redirectUri) { this.redirectUri = redirectUri; }
        public boolean oauthConfigured() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
        public boolean tokenConfigured() {
            return token != null && !token.isBlank() && repo != null && repo.contains("/");
        }
    }

    public static class Email {
        private String webhookSecret = "dev-email-webhook-secret";
        public String getWebhookSecret() { return webhookSecret; }
        public void setWebhookSecret(String webhookSecret) { this.webhookSecret = webhookSecret; }
    }

    public static class Mcp {
        private int rateLimitPerMinute = 60;
        private int maxResultChars = 40_000;
        public int getRateLimitPerMinute() { return rateLimitPerMinute; }
        public void setRateLimitPerMinute(int rateLimitPerMinute) { this.rateLimitPerMinute = rateLimitPerMinute; }
        public int getMaxResultChars() { return maxResultChars; }
        public void setMaxResultChars(int maxResultChars) { this.maxResultChars = maxResultChars; }
    }
}
