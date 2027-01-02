package com.watchdog.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TelegramSenderTest {

    private HttpServer server;
    private String base;
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private int status = 200;
    private String reply = "{\"ok\":true}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            path.set(ex.getRequestURI().getPath());
            body.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void postsTheMessageToTheBotApi() throws Exception {
        new TelegramSender("123:ABC", base).send("987654", "subject", "hello there");

        assertThat(path.get()).isEqualTo("/bot123:ABC/sendMessage");
        assertThat(body.get()).contains("\"chat_id\":\"987654\"").contains("hello there");
    }

    @Test
    void reportsWhyTelegramRejectedTheMessage() {
        status = 400;
        reply = "{\"ok\":false,\"description\":\"Bad Request: chat not found\"}";

        assertThatThrownBy(() -> new TelegramSender("123:ABC", base).send("987654", "s", "t"))
                .hasMessageContaining("chat not found");
    }

    @Test
    void refusesToSendWithoutABotToken() {
        assertThatThrownBy(() -> new TelegramSender("", base).send("987654", "s", "t"))
                .hasMessageContaining("not configured");
    }
}