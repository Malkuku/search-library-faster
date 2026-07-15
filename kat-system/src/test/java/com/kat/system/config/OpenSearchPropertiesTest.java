package com.kat.system.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenSearchPropertiesTest {

    @Test
    void acceptsValidAnonymousAndBasicAuthConfigurations() {
        OpenSearchProperties anonymous = validProperties();
        assertThatCode(anonymous::validate).doesNotThrowAnyException();

        OpenSearchProperties basicAuth = validProperties();
        basicAuth.setUsername("admin");
        basicAuth.setPassword("secret");
        assertThatCode(basicAuth::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsIncompleteAuthenticationWithoutNullPointerException() {
        OpenSearchProperties properties = validProperties();
        properties.setUsername("admin");

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("username")
                .hasMessageContaining("password");
    }

    @Test
    void rejectsInvalidUrlAndNonPositiveTimeouts() {
        OpenSearchProperties invalidUrl = validProperties();
        invalidUrl.setUrl("localhost:9200");
        assertThatThrownBy(invalidUrl::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("absolute http or https URL");

        OpenSearchProperties invalidTimeout = validProperties();
        invalidTimeout.setConnectTimeout(Duration.ZERO);
        assertThatThrownBy(invalidTimeout::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("connect-timeout")
                .hasMessageContaining("greater than zero");
    }

    private OpenSearchProperties validProperties() {
        OpenSearchProperties properties = new OpenSearchProperties();
        properties.setUrl("https://localhost:9200");
        return properties;
    }
}
