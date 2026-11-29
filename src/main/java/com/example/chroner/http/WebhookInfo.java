package com.example.chroner.http;

public class WebhookInfo {
    private final String url;
    private final String secret;

    public WebhookInfo(String url, String secret) {
        this.url = url;
        this.secret = secret;
    }

    public String getUrl() {
        return url;
    }

    public String getSecret() {
        return secret;
    }
}
