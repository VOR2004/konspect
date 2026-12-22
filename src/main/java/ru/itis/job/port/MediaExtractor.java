package ru.itis.job.port;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;

import ru.itis.job.exception.JobFailure;

/** Проверяет дорожки видео и извлекает выбранную часть моноаудио. */
public interface MediaExtractor {
    double probe(URI video) throws IOException, JobFailure;
    void extract(URI video, double start, double duration, AudioSink sink) throws IOException, JobFailure;
    /** Принимает поток аудио, пока процесс извлечения работает. */
    @FunctionalInterface interface AudioSink { void receive(InputStream audio) throws IOException; }
}
