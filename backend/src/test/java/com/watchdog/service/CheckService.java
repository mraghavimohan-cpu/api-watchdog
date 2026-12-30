package com.watchdog.service;

import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;

@Service
public class CheckService {

    // TODO: redirects can point to internal hosts; re-run UrlGuard on each hop for full protection.
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    /** Always false in production. Tests set it to true so they can call a fake server on localhost. */
    private final boolean allowPrivateHosts;

    public CheckService(@Value("${watchdog.allow-private-hosts:false}") boolean allowPrivateHosts) {
        this.allowPrivateHosts = allowPrivateHosts;
    }

    public CheckResult check(Monitor m) {
        CheckResult r = new CheckResult();
        r.setMonitorId(m.getId());
        r.setCheckedAt(Instant.now());
        long start = System.nanoTime();
        try {
            if (!allowPrivateHosts) {
                UrlGuard.assertPublic(m.getUrl());
            }
            HttpRequest req = HttpRequest.newBuilder(URI.create(m.getUrl()))
                    .timeout(Duration.ofMillis(m.getTimeoutMs()))
                    .header("User-Agent", "API-Watchdog/0.1")
                    .GET().build();
            HttpResponse<Void> res = client.send(req, HttpResponse.BodyHandlers.discarding());
            r.setStatusCode(res.statusCode());
            r.setSuccess(res.statusCode() == m.getExpectedStatus());
            if (!r.isSuccess()) {
                r.setError("Expected " + m.getExpectedStatus() + " but got " + res.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            r.setSuccess(false);
            r.setError("Check interrupted");
        } catch (Exception e) {
            r.setSuccess(false);
            r.setError(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        r.setResponseMs((System.nanoTime() - start) / 1_000_000);
        return r;
    }
}