package ru.itis.job.model;

import java.util.UUID;

/** Результат захвата этапа с токеном владельца для защиты от повторной доставки. */
public record WorkClaim(State state, Job job, JobEvent event, UUID token, Progress progress, int attempt) {
    /** Захват получен, временно занят либо событие уже устарело. */
    public enum State { CLAIMED, BUSY, OBSOLETE }
}
