package ru.itis.infrastructure.ai;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

import ru.itis.infrastructure.http.CloudApiException;
import ru.itis.infrastructure.http.CloudHttp;
import ru.itis.job.exception.JobFailure;
import ru.itis.job.port.SummaryGenerator;
import ru.itis.support.ClasspathResources;

import com.google.gson.*;

/** Запрашивает краткий конспект в AI Studio с отдельными промптами сокращения и объединения. */
public final class YandexSummaryGenerator implements SummaryGenerator {
    private final CloudHttp http;
    private final String model;
    private final URI endpoint;
    public YandexSummaryGenerator(CloudHttp http, String model) {
        this(http, model, URI.create("https://ai.api.cloud.yandex.net/v1/chat/completions"));
    }
    public YandexSummaryGenerator(CloudHttp http, String model, URI endpoint) { this.http = http; this.model = model; this.endpoint = endpoint; }

    @Override
    public String generate(String text, boolean merge) throws IOException, JobFailure {
        String prompt = ClasspathResources.text(merge ? "/prompts/merge.txt" : "/prompts/summary.txt");
        for (int maxTokens : new int[]{2000, 4000}) {
            var body = new JsonObject();
            body.addProperty("model", model);
            body.addProperty("max_tokens", maxTokens);
            body.addProperty("temperature", 0.2);
            var messages = new JsonArray();
            var system = new JsonObject(); system.addProperty("role", "system"); system.addProperty("content", prompt);
            var user = new JsonObject(); user.addProperty("role", "user"); user.addProperty("content", text);
            messages.add(system); messages.add(user); body.add("messages", messages);
            try {
                var response = CloudHttp.json(http.request("POST", endpoint, body, Duration.ofSeconds(120)));
                var choice = response.getAsJsonArray("choices").get(0).getAsJsonObject();
                String reason = choice.get("finish_reason").getAsString();
                if (reason.equals("length")) { continue; }
                if (!reason.equals("stop")) { throw JobFailure.summaryRefused(); }
                String summary = choice.getAsJsonObject("message").get("content").getAsString().strip();
                if (summary.isEmpty()) { throw JobFailure.emptySummary(); }
                return summary;
            } catch (CloudApiException exception) {
                if (exception.permanent()) { throw JobFailure.summaryRejected(); }
                throw exception;
            }
        }
        throw JobFailure.summaryTooLong();
    }
}
