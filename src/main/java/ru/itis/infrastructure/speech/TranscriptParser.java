package ru.itis.infrastructure.speech;

import java.io.IOException;
import java.util.*;

import ru.itis.infrastructure.http.CloudHttp;
import ru.itis.support.Messages;

import com.google.gson.JsonObject;

/** Собирает NDJSON-расшифровку, заменяя исходные фразы нормализованными без дублирования. */
final class TranscriptParser {
    private TranscriptParser() { }

    static String parse(String response) throws IOException {
        // A normalized final replaces its original final; never append both versions.
        Map<String, String> phrases = new LinkedHashMap<>();
        Map<String, Integer> counters = new HashMap<>();
        for (String line : response.split("\\R")) {
            if (line.isBlank()) { continue; }
            JsonObject envelope = CloudHttp.json(line);
            if (envelope.has("error")) { throw new IOException(Messages.get("speech.stream.failed")); }
            JsonObject item = envelope.has("result") ? envelope.getAsJsonObject("result") : envelope;
            if (item.has("final")) {
                JsonObject result = item.getAsJsonObject("final");
                String channel = result.has("channelTag") ? result.get("channelTag").getAsString() : "0";
                int index = counters.getOrDefault(channel, 0);
                counters.put(channel, index + 1);
                var alternatives = result.getAsJsonArray("alternatives");
                if (alternatives != null && !alternatives.isEmpty()) {
                    phrases.put(channel + ":" + index, alternatives.get(0).getAsJsonObject().get("text").getAsString());
                }
            }
            if (item.has("finalRefinement")) {
                JsonObject refinement = item.getAsJsonObject("finalRefinement");
                if (refinement.has("normalizedText")) {
                    var normalized = refinement.getAsJsonObject("normalizedText");
                    String channel = normalized.has("channelTag") ? normalized.get("channelTag").getAsString() : "0";
                    var alternatives = normalized.getAsJsonArray("alternatives");
                    if (alternatives != null && !alternatives.isEmpty()) {
                        phrases.put(channel + ":" + refinement.get("finalIndex").getAsString(),
                                alternatives.get(0).getAsJsonObject().get("text").getAsString());
                    }
                }
            }
        }
        return String.join("\n", phrases.values()).strip();
    }

}
