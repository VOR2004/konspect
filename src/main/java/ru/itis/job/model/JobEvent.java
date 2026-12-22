package ru.itis.job.model;

import java.time.Instant;
import java.util.UUID;

/** Версионированное событие запуска одного этапа общей очереди задач. */
public record JobEvent(UUID id, UUID jobId, Instant createdAt, Stage stage, long version, Instant availableAt) {
    public JobEvent(UUID id, UUID jobId, Instant createdAt) {
        this(id, jobId, createdAt, Stage.VALIDATE, 0, createdAt);
    }
    public static JobEvent forJob(Job job) { return new JobEvent(job.id(), job.id(), job.createdAt()); }
    public String messageBody() {
        return "{\"event_id\":\"%s\",\"job_id\":\"%s\",\"stage\":\"%s\",\"version\":%d}"
                .formatted(id, jobId, stage.name(), version);
    }
}
