package ru.itis.infrastructure.media;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;

import ru.itis.job.exception.JobFailure;
import ru.itis.job.port.MediaExtractor;

import com.google.gson.*;

/** Проверяет MP4 через ffprobe и извлекает моно OggOpus через FFmpeg. */
public final class FfmpegMediaExtractor implements MediaExtractor {
    private final ProcessRunner runner;
    public FfmpegMediaExtractor() { this(new ProcessRunner()); }
    FfmpegMediaExtractor(ProcessRunner runner) { this.runner = runner; }

    @Override
    public double probe(URI video) throws IOException, JobFailure {
        String response;
        try {
            response = runner.capture(List.of("ffprobe", "-v", "error", "-rw_timeout", "20000000",
                    "-show_entries", "format=duration,format_name:stream=codec_type,duration", "-of", "json", video.toString()), Duration.ofSeconds(40));
        } catch (IOException exception) {
            throw JobFailure.unreadableVideo();
        }
        return parseProbe(response);
    }

    static double parseProbe(String response) throws JobFailure {
        try {
            JsonObject json = JsonParser.parseString(response).getAsJsonObject();
            boolean video = false;
            boolean audio = false;
            double audioDuration = Double.NaN;
            for (var item : json.getAsJsonArray("streams")) {
                String type = item.getAsJsonObject().get("codec_type").getAsString();
                video |= type.equals("video");
                if (type.equals("audio") && !audio) {
                    var stream = item.getAsJsonObject();
                    if (stream.has("duration")) {
                        try { audioDuration = stream.get("duration").getAsDouble(); }
                        catch (NumberFormatException ignored) { }
                    }
                    audio = true;
                }
            }
            if (!video) { throw JobFailure.noVideoTrack(); }
            if (!audio) { throw JobFailure.noAudioTrack(); }
            var format = json.getAsJsonObject("format");
            if (!List.of(format.get("format_name").getAsString().split(",")).contains("mp4")) {
                throw JobFailure.invalidContainer();
            }
            double duration = format.get("duration").getAsDouble();
            if (Double.isFinite(audioDuration) && audioDuration > 0) { duration = Math.min(duration, audioDuration); }
            if (!Double.isFinite(duration) || duration <= 0) { throw JobFailure.damagedVideo(); }
            return duration;
        } catch (RuntimeException exception) { throw JobFailure.invalidMediaInfo(); }
    }

    @Override
    public void extract(URI video, double start, double duration, AudioSink sink) throws IOException {
        runner.stream(List.of("ffmpeg", "-nostdin", "-v", "error", "-rw_timeout", "20000000",
                "-ss", Double.toString(start), "-i", video.toString(), "-t", Double.toString(duration),
                "-map", "0:a:0", "-vn", "-ac", "1", "-ar", "16000", "-c:a", "libopus", "-b:a", "32k",
                "-f", "ogg", "pipe:1"), Duration.ofSeconds(420), sink);
    }
}
