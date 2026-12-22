package ru.itis.infrastructure.http;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.*;

import ru.itis.config.AppConfig;
import ru.itis.support.Messages;

import com.google.gson.*;

/** Выполняет авторизованные HTTP-запросы облачных клиентов с ограничением времени. */
public final class CloudHttp implements AutoCloseable {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String folder;
    private final IamTokenProvider tokens;

    public CloudHttp(AppConfig config) {
        this(config.require("FOLDER_ID"), config.get("YDB_AUTH_MODE", "metadata").equals("metadata")
                ? null : config.require("YC_TOKEN"),
                URI.create("http://169.254.169.254/computeMetadata/v1/instance/service-accounts/default/token"));
    }
    CloudHttp(String folder, String token, URI metadata) { this.folder = folder; this.tokens = new IamTokenProvider(client, token, metadata); }

    public String request(String method, URI uri, JsonObject body, Duration timeout) throws IOException {
        var request = HttpRequest.newBuilder(uri).timeout(timeout).header("Authorization", "Bearer " + tokens.token())
                .header("x-folder-id", folder).header("OpenAI-Project", folder).header("x-data-logging-enabled", "false");
        if (body != null) { request.header("Content-Type", "application/json"); }
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body.toString()));
        var response = send(request.build());
        if (response.statusCode() < 200 || response.statusCode() >= 300) { throw new CloudApiException(response.statusCode()); }
        if (response.body().length() > 32 * 1024 * 1024) { throw new IOException(Messages.get("cloud.response.large")); }
        return response.body();
    }
    private HttpResponse<String> send(HttpRequest request) throws IOException {
        try { return client.send(request, HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8)); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IOException(Messages.get("cloud.interrupted"), exception); }
    }
    public static JsonObject json(String value) throws IOException {
        try { return JsonParser.parseString(value).getAsJsonObject(); }
        catch (JsonParseException | IllegalStateException exception) { throw new IOException(Messages.get("cloud.json.invalid"), exception); }
    }
    @Override
    public void close() { client.close(); }
}
