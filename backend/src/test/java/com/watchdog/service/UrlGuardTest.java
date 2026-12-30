package com.watchdog.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "http://localhost:8080",
            "http://127.0.0.1",
            "http://0.0.0.0",
            "http://[::1]",
            "http://10.0.0.5",
            "http://192.168.1.1/admin",
            "http://172.16.0.1",
            "http://169.254.169.254/latest/meta-data"
    })
    void blocksPrivateAndInternalAddresses(String url) {
        assertThatThrownBy(() -> UrlGuard.assertPublic(url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "file:///etc/passwd",
            "ftp://example.com",
            "javascript:alert(1)",
            "http://",
            "not a url"
    })
    void blocksOtherSchemesAndBrokenUrls(String url) {
        assertThatThrownBy(() -> UrlGuard.assertPublic(url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void allowsPublicIpAddresses() {
        assertThatCode(() -> UrlGuard.assertPublic("http://8.8.8.8")).doesNotThrowAnyException();
        assertThatCode(() -> UrlGuard.assertPublic("https://1.1.1.1/health")).doesNotThrowAnyException();
    }
}