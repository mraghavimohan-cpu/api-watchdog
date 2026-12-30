package com.watchdog.service;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.watchdog.model.CheckResult;
import com.watchdog.model.Monitor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class CheckServiceTest {

    private static HttpServer server;
    private static String base;

    private final CheckService checker = new CheckService(true);

    @BeforeAll
    static void startFakeServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> reply(ex, 200));
        server.createContext("/error", ex -> reply(ex, 500));
        server.createContext("/slow", ex -> { sleep(1000); reply(ex, 200); });
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stopFakeServer() {
        server.stop(0);
    }

    private static void reply(HttpExchange ex, int status) throws IOException {
        ex.sendResponseHeaders(status, -1);
        ex.close();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Monitor monitor(String url, int expectedStatus, int timeoutMs) {
        Monitor m = new Monitor();
        m.setUrl(url);
        m.setExpectedStatus(expectedStatus);
        m.setTimeoutMs(timeoutMs);
        return m;
    }

    @Test
    void healthySiteIsReportedAsSuccess() {
        CheckResult r = checker.check(monitor(base + "/ok", 200, 3000));

        assertThat(r.isSuccess()).isTrue();
        assertThat(r.getStatusCode()).isEqualTo(200);
        assertThat(r.getError()).isNull();
    }

    @Test
    void serverErrorIsReportedAsFailureWithReason() {
        CheckResult r = checker.check(monitor(base + "/error", 200, 3000));

        assertThat(r.isSuccess()).isFalse();
        assertThat(r.getStatusCode()).isEqualTo(500);
        assertThat(r.getError()).contains("Expected 200 but got 500");
    }

    @Test
    void expectedStatusIsRespected() {
        CheckResult r = checker.check(monitor(base + "/error", 500, 3000));

        assertThat(r.isSuccess()).isTrue();
    }

    @Test
    void slowSiteTimesOutInsteadOfHanging() {
        CheckResult r = checker.check(monitor(base + "/slow", 200, 300));

        assertThat(r.isSuccess()).isFalse();
        assertThat(r.getError()).contains("Timeout");
        assertThat(r.getResponseMs()).isLessThan(900);
    }

    @Test
    void closedPortIsReportedAsFailure() {
        CheckResult r = checker.check(monitor("http://127.0.0.1:1/", 200, 3000));

        assertThat(r.isSuccess()).isFalse();
        assertThat(r.getError()).isNotBlank();
    }

    @Test
    void privateAddressesAreBlockedInProductionMode() {
        CheckService production = new CheckService(false);

        CheckResult r = production.check(monitor(base + "/ok", 200, 3000));

        assertThat(r.isSuccess()).isFalse();
        assertThat(r.getError()).contains("Private or internal");
    }

    @Test
    void manySlowChecksRunAtTheSameTime() throws ExecutionException, InterruptedException {
        long start = System.nanoTime();
        List<Future<CheckResult>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                Monitor m = monitor(base + "/slow", 200, 5000);
                futures.add(pool.submit(() -> checker.check(m)));
            }
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        for (Future<CheckResult> f : futures) {
            assertThat(f.get().isSuccess()).isTrue();
        }
        assertThat(elapsedMs).isLessThan(5000);
    }
}