package com.kat.system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.beans.factory.InitializingBean;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;

@ConfigurationProperties(prefix = "app.opensearch")
public class OpenSearchProperties implements InitializingBean {

    private String url;
    private String username;
    private String password;
    private Duration connectTimeout = Duration.ofSeconds(5);
    private Duration socketTimeout = Duration.ofSeconds(30);
    private final Ssl ssl = new Ssl();

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getSocketTimeout() {
        return socketTimeout;
    }

    public void setSocketTimeout(Duration socketTimeout) {
        this.socketTimeout = socketTimeout;
    }

    public Ssl getSsl() {
        return ssl;
    }

    @Override
    public void afterPropertiesSet() {
        validate();
    }

    public void validate() {
        URI endpoint = parseEndpoint();
        if (!("http".equalsIgnoreCase(endpoint.getScheme()) || "https".equalsIgnoreCase(endpoint.getScheme()))
                || endpoint.getHost() == null) {
            throw new IllegalStateException("app.opensearch.url must be an absolute http or https URL");
        }
        boolean hasUsername = hasText(username);
        boolean hasPassword = hasText(password);
        if (hasUsername != hasPassword) {
            throw new IllegalStateException(
                    "app.opensearch.username and app.opensearch.password must either both be set or both be empty");
        }
        requirePositive(connectTimeout, "app.opensearch.connect-timeout");
        requirePositive(socketTimeout, "app.opensearch.socket-timeout");
    }

    private URI parseEndpoint() {
        if (!hasText(url)) {
            throw new IllegalStateException("app.opensearch.url must not be blank");
        }
        try {
            return new URI(url);
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("app.opensearch.url must be a valid URL", exception);
        }
    }

    private void requirePositive(Duration value, String propertyName) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalStateException(propertyName + " must be greater than zero");
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public static class Ssl {
        private boolean trustAll;

        public boolean isTrustAll() {
            return trustAll;
        }

        public void setTrustAll(boolean trustAll) {
            this.trustAll = trustAll;
        }
    }
}
