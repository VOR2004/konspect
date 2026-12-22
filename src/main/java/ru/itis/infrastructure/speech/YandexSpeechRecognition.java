package ru.itis.infrastructure.speech;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

import ru.itis.infrastructure.http.CloudApiException;
import ru.itis.infrastructure.http.CloudHttp;
import ru.itis.job.exception.JobFailure;
import ru.itis.job.port.SpeechRecognition;

import com.google.gson.*;

/** Адаптер асинхронного SpeechKit v3 с автоматическим определением языка. */
public final class YandexSpeechRecognition implements SpeechRecognition {
    private final CloudHttp http;
    private final URI endpoint;
    private final URI operations;
    public YandexSpeechRecognition(CloudHttp http) {
        this(http, URI.create("https://stt.api.cloud.yandex.net/stt/v3/"), URI.create("https://operation.api.cloud.yandex.net/operations/"));
    }
    public YandexSpeechRecognition(CloudHttp http, URI endpoint, URI operations) { this.http = http; this.endpoint = endpoint; this.operations = operations; }

    @Override
    public String start(URI audio) throws IOException, JobFailure {
        var body = new JsonObject();
        body.addProperty("uri", audio.toString());
        body.add("recognitionModel", JsonParser.parseString("""
                {"model":"general","audioFormat":{"containerAudio":{"containerAudioType":"OGG_OPUS"}},
                 "textNormalization":{"textNormalization":"TEXT_NORMALIZATION_ENABLED"},
                 "languageRestriction":{"restrictionType":"WHITELIST","languageCode":["auto"]}}
                """));
        try {
            var result = CloudHttp.json(http.request("POST", endpoint.resolve("recognizeFileAsync"), body, Duration.ofSeconds(30)));
            return result.get("id").getAsString();
        } catch (CloudApiException exception) {
            if (exception.permanent()) { throw JobFailure.speechRejected(); }
            throw exception;
        }
    }

    @Override
    public Optional<String> result(String operation) throws IOException, JobFailure {
        String id = URLEncoder.encode(operation, StandardCharsets.UTF_8);
        var state = CloudHttp.json(http.request("GET", operations.resolve(id), null, Duration.ofSeconds(15)));
        if (!state.has("done") || !state.get("done").getAsBoolean()) { return Optional.empty(); }
        if (state.has("error")) { throw JobFailure.recognitionFailed(); }
        String response = http.request("GET", endpoint.resolve("getRecognition?operationId=" + id), null, Duration.ofSeconds(45));
        return Optional.of(TranscriptParser.parse(response));
    }

    @Override
    public void delete(String operation) throws IOException {
        try {
            http.request("DELETE", endpoint.resolve("deleteRecognition?operationId="
                    + URLEncoder.encode(operation, StandardCharsets.UTF_8)), null, Duration.ofSeconds(15));
        } catch (CloudApiException exception) { if (exception.status() != 404) { throw exception; } }
    }
}
