package ru.itis.infrastructure.media;

import java.io.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;

import ru.itis.job.port.MediaExtractor;
import ru.itis.support.Messages;

/** Запускает FFmpeg и ffprobe без оболочки, ограничивая время и объём вывода. */
public final class ProcessRunner {
    public void stream(List<String> command, Duration timeout, MediaExtractor.AudioSink sink) throws IOException {
        Process process = new ProcessBuilder(command).start();
        try (var watchdog = Executors.newSingleThreadScheduledExecutor()) {
            var stop = watchdog.schedule(process::destroyForcibly, timeout.toMillis(), TimeUnit.MILLISECONDS);
            Thread errors = Thread.ofVirtual().start(() -> {
                try (var input = process.getErrorStream()) { input.transferTo(OutputStream.nullOutputStream()); }
                catch (IOException ignored) { }
            });
            try {
                try (var output = process.getInputStream()) { sink.receive(output); }
                if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) { throw new IOException(Messages.get("media.timeout")); }
                if (process.exitValue() != 0) { throw new IOException(Messages.get("media.process.failed") + process.exitValue()); }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IOException(Messages.get("media.interrupted"), exception);
            } finally {
                stop.cancel(false);
                process.destroyForcibly();
                try { errors.join(1000); }
                catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
            }
        } finally { process.destroyForcibly(); }
    }

    public String capture(List<String> command, Duration timeout) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        stream(command, timeout, source -> {
            byte[] bytes = source.readNBytes(65_537);
            if (bytes.length > 65_536) { throw new IOException(Messages.get("media.probe.large")); }
            output.write(bytes);
        });
        return output.toString(java.nio.charset.StandardCharsets.UTF_8);
    }
}
