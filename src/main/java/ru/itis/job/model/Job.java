package ru.itis.job.model;

import java.time.Instant;
import java.util.UUID;

/** Публичное состояние задачи: исходная лекция, статус, ошибка и результат. */
public record Job(UUID id, Instant createdAt, String title, String videoUrl, JobStatus status,
                  String error, String videoKey, String pdfKey, Stage stage) {
    public Job(UUID id, Instant createdAt, String title, String videoUrl, JobStatus status) {
        this(id, createdAt, title, videoUrl, status, "", "", "", Stage.VALIDATE);
    }
    public Job(UUID id, Instant createdAt, String title, String videoUrl, JobStatus status,
               String error, String videoKey) {
        this(id, createdAt, title, videoUrl, status, error, videoKey, "", Stage.VALIDATE);
    }
    public Job with(Transition result) {
        return new Job(id, createdAt, title, videoUrl, result.status(), result.error(),
                result.videoKey(), result.pdfKey(), result.stage());
    }
    public boolean terminal() { return status == JobStatus.FAILED || status == JobStatus.SUCCEEDED; }
}
