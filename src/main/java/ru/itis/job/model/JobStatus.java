package ru.itis.job.model;

import ru.itis.support.Messages;

/** Четыре пользовательских статуса задачи, предусмотренные заданием. */
public enum JobStatus {
    QUEUED("status.queued"),
    PROCESSING("status.processing"),
    SUCCEEDED("status.succeeded"),
    FAILED("status.failed");

    private final String label;

    JobStatus(String label) {
        this.label = label;
    }

    public String label() {
        return Messages.get(label);
    }
}
