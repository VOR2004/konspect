package ru.itis.infrastructure.http;

import java.io.IOException;

/** Хранит только HTTP-статус облачного API, не раскрывая токены и тело ответа. */
public final class CloudApiException extends IOException {
    private final int status;
    public CloudApiException(int status) { super("Cloud API HTTP " + status); this.status = status; }
    public int status() { return status; }
    public boolean permanent() { return status >= 400 && status < 500 && status != 408 && status != 409 && status != 429; }
}
