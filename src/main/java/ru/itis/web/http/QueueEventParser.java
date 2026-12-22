package ru.itis.web.http;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import ru.itis.job.model.JobEvent;
import ru.itis.job.model.Stage;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Читает одно версионированное событие из JSON-конверта триггера Message Queue. */
public final class QueueEventParser {
    private QueueEventParser() { }

    public static JobEvent parse(byte[] body) {
        var messages = JsonParser.parseString(new String(body, StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonArray("messages");
        if (messages.size() != 1) {
            throw new IllegalArgumentException();
        }
        String message = messages.get(0).getAsJsonObject().getAsJsonObject("details")
                .getAsJsonObject("message").get("body").getAsString();
        JsonObject data = JsonParser.parseString(message).getAsJsonObject();
        long version = data.get("version").getAsLong();
        if (version < 0) { throw new IllegalArgumentException(); }
        return new JobEvent(UUID.fromString(data.get("event_id").getAsString()),
                UUID.fromString(data.get("job_id").getAsString()), Instant.now(),
                Stage.valueOf(data.get("stage").getAsString()), version, Instant.now());
    }
}
