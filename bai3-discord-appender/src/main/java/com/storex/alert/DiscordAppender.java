package com.storex.alert;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public class DiscordAppender extends AppenderBase<ILoggingEvent> {
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();
    private String webhookUrl;

    public void setWebhookUrl(String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (event.getLevel() != Level.ERROR || webhookUrl == null || webhookUrl.isBlank()) {
            return;
        }
        try {
            String message = event.getFormattedMessage();
            if (message.length() > 3500) message = message.substring(0, 3500) + "...";
            String json = mapper.writeValueAsString(Map.of(
                    "allowed_mentions", Map.of("parse", List.of()),
                    "embeds", List.of(Map.of(
                            "title", "StoreX - ERROR",
                            "description", message,
                            "color", 15158332
                    ))
            ));
            HttpRequest request = HttpRequest.newBuilder(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                addWarn("Discord webhook returned HTTP " + response.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            addWarn("Discord webhook interrupted");
        } catch (Exception e) {
            // Không log lại qua SLF4J để tránh đệ quy; không in URL webhook.
            addWarn("Discord webhook failed: " + e.getClass().getSimpleName());
        }
    }
}
