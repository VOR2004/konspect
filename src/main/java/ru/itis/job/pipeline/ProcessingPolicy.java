package ru.itis.job.pipeline;

import java.time.Duration;

/** Сроки этапов, повторных попыток и безопасной очистки после завершения обработки. */
public final class ProcessingPolicy {
    public static final Duration RETRY_DELAY = Duration.ofSeconds(20);
    public static final Duration CLEANUP_RETRY_DELAY = Duration.ofMinutes(5);
    public static final Duration RECOGNITION_POLL_DELAY = Duration.ofSeconds(20);
    public static final Duration JOB_TIMEOUT = Duration.ofMinutes(14);
    public static final Duration LEASE = Duration.ofSeconds(640);
    public static final Duration CLEANUP_DELAY = Duration.ofSeconds(660);
    public static final Duration STAGE_TIMEOUT = Duration.ofSeconds(420);
    public static final Duration VIDEO_LINK_LIFETIME = Duration.ofMinutes(15);
    public static final Duration AUDIO_LINK_LIFETIME = Duration.ofHours(1);
    public static final Duration PDF_LINK_LIFETIME = Duration.ofMinutes(5);
    public static final int AUDIO_PART_SECONDS = 600;
    public static final int TEXT_CHUNK_CHARACTERS = 4000;
    public static final int MAX_ATTEMPTS = 3;

    private ProcessingPolicy() { }
}
