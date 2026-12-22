package ru.itis.job.model;

import java.time.Instant;

/** Результат попытки: следующее состояние задачи и время запуска следующего этапа. */
public record Transition(Stage stage, Progress progress, JobStatus status, String error,
                         String videoKey, String pdfKey, Instant nextAt, int attempts, long finishedAt) {
}
