package ru.itis.job.model;

import java.util.UUID;

/** Единые ключи временных файлов и итоговых PDF в приватном бакете. */
public final class JobObjectKeys {
    private JobObjectKeys() { }

    public static String temporaryPrefix(UUID jobId) {
        return "tmp/" + jobId + "/";
    }

    public static String attemptPrefix(UUID jobId, UUID token) {
        return temporaryPrefix(jobId) + token + "/";
    }

    public static String pdf(UUID jobId) {
        return "pdf/" + jobId + ".pdf";
    }
}
