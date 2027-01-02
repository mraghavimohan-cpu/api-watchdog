package com.watchdog.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.watchdog.model.AlertChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Component
public class TelegramSender implements AlertSender {

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();

    private final String token;
    private final String apiBase;

    public TelegramSender(@Value("${watchdog.telegram.bot-token:}") String token,
                          @Value("${watchdog.telegram.api-base:https://api.telegram.org}") String apiBase) {
        this.token = token;
        this.apiBase = apiBase;
    }

    @Override
    public AlertChannel.Type type() {
        return AlertChannel.Type.TELEGRAM;
    }

    @Override
    public void send(String chatId, String subject, String text) throws Exception {
        if (token.isBlank()) {
            throw new IllegalStateException("Telegram is not configured on the server (set TELEGRAM_BOT_TOKEN)");
        }
        URI uri;
        try {
            uri = URI.create(apiBase + "/bot" + token + "/sendMessage");
        } catch (IllegalArgumentException e) {
            // Do not echo the exception: its message would contain the bot token.
            throw new IllegalStateException("The Telegram bot token is malformed");
        }
        String json = mapper.writeValueAsString(Map.of("chat_id", chatId, "text", text));
        HttpRequest req = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) {
            throw new IllegalStateException("Telegram rejected the message: " + description(res.body()));
        }
    }

    private String description(String body) {
        try {
            return mapper.readTree(body).path("description").asText("unknown error");
        } catch (Exception e) {
            return "unknown error";
        }
    }
}