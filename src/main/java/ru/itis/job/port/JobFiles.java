package ru.itis.job.port;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import ru.itis.job.port.VideoStorage;

/** Доступ к приватным файлам задачи: потоки, тексты, PDF, подписанные ссылки и очистка. */
public interface JobFiles extends VideoStorage, AutoCloseable {
    URI signedGet(String key, Duration lifetime, boolean attachment);
    void putAudio(String key, InputStream source, long deadlineNanos) throws IOException;
    void putText(String key, String text) throws IOException;
    String readText(String key) throws IOException;
    void putPdf(String key, byte[] bytes) throws IOException;
    void cleanup(UUID jobId, boolean removePdf) throws IOException;
    @Override default void close() { }
}
