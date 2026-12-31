package com.prreview.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "github")
public class GitHubProperties {

    /** Personal access token or GitHub App installation token used to call the GitHub REST API. */
    private String token;

    /** Secret configured on the GitHub webhook, used to validate the HMAC signature. */
    private String webhookSecret;

    /** Base URL for the GitHub REST API (override for GitHub Enterprise). */
    private String apiBaseUrl = "https://api.github.com";

    /** Login of the bot account - used to avoid replying to its own comments. */
    private String botUsername = "pr-review-bot";

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }

    public void setWebhookSecret(String webhookSecret) {
        this.webhookSecret = webhookSecret;
    }

    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }

    public String getBotUsername() {
        return botUsername;
    }

    public void setBotUsername(String botUsername) {
        this.botUsername = botUsername;
    }
}

