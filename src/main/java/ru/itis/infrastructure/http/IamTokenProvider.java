package ru.itis.infrastructure.http;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.time.Instant;

import ru.itis.support.Messages;

import com.google.gson.JsonObject;

/** Обновляет IAM-токен из метаданных и кэширует его до истечения срока действия. */
final class IamTokenProvider {
    private final HttpClient client;
    private final String fixedToken;
    private final URI metadata;
    private String accessToken;
    private Instant refreshAt = Instant.EPOCH;

    IamTokenProvider(HttpClient client, String fixedToken, URI metadata) {
        this.client = client;
        this.fixedToken = fixedToken;
        this.metadata = metadata;
    }

    synchronized String token() throws IOException {
        if (fixedToken != null) { return fixedToken; }
        if (accessToken == null || !Instant.now().isBefore(refreshAt)) {
            var request = HttpRequest.newBuilder(metadata).header("Metadata-Flavor", "Google")
                    .timeout(Duration.ofSeconds(5)).GET().build();
            java.net.http.HttpResponse<String> response;
            try { response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8)); }
            catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IOException(Messages.get("cloud.interrupted"), exception);
            }
            if (response.statusCode() != 200) { throw new IOException(Messages.get("cloud.token.failed")); }
            JsonObject json = CloudHttp.json(response.body());
            accessToken = json.get("access_token").getAsString();
            refreshAt = Instant.now().plusSeconds(Math.max(1, json.get("expires_in").getAsLong() - 60));
        }
        return accessToken;
    }

}
